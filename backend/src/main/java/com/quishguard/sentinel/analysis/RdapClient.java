package com.quishguard.sentinel.analysis;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.quishguard.sentinel.entity.UrlAnalysisCacheEntity;
import com.quishguard.sentinel.repository.UrlAnalysisCacheRepository;
import com.quishguard.sentinel.util.HashUtil;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.URL;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.stream.Collectors;

/**
 * RDAP client — fetches domain registration date → age in days.
 *
 * Uses java.net.HttpURLConnection (blocking, safe inside CompletableFuture threads).
 * WebClient .block() cannot be called from non-reactor threads (throws IllegalStateException),
 * so we use plain Java HTTP here.
 *
 * Endpoints tried in order:
 *   1. https://rdap.org/domain/<domain>
 *   2. https://rdap.verisign.com/com/v1/domain/<sld>   (.com / .net)
 *   3. https://rdap.afilias.net/rdap/domain/<sld>      (.org / .info)
 *
 * Cache TTL: 7 days.
 */
@Service
public class RdapClient {

    private static final Logger  log            = LoggerFactory.getLogger(RdapClient.class);
    private static final long    CACHE_TTL_DAYS = 7;
    private static final int     TIMEOUT_MS     = 7000;

    private final UrlAnalysisCacheRepository cacheRepository;
    private final ObjectMapper               om = new ObjectMapper();

    public RdapClient(org.springframework.web.reactive.function.client.WebClient.Builder ignored,
                      UrlAnalysisCacheRepository cacheRepository) {
        // WebClient.Builder injected for Spring compatibility but not used here
        this.cacheRepository = cacheRepository;
    }

    // ─────────────────────────────────────────────────────────────────────────
    public Integer getDomainAge(String url) {
        String domain = extractRegistrableDomain(url);
        if (domain == null) {
            log.debug("RDAP: could not extract domain from url={}", url);
            return null;
        }

        // ── Cache ─────────────────────────────────────────────────────────────
        String cacheKey = HashUtil.sha256Hex("rdap3:" + domain);
        Integer cached  = readCache(cacheKey);
        if (cached != null) {
            log.debug("RDAP cache hit domain={} age={}d", domain, cached);
            return cached;
        }

        String tld = tldOf(domain);
        String sld = sldOf(domain);

        // ── Try endpoints ─────────────────────────────────────────────────────
        Integer age = httpGet("https://rdap.org/domain/" + domain);

        if (age == null && ("com".equals(tld) || "net".equals(tld))) {
            age = httpGet("https://rdap.verisign.com/com/v1/domain/" + sld);
        }

        if (age == null && ("org".equals(tld) || "info".equals(tld))) {
            age = httpGet("https://rdap.afilias.net/rdap/domain/" + sld);
        }

        if (age != null) {
            saveCache(cacheKey, domain, age);
            log.info("RDAP: domain={} age={}d", domain, age);
        } else {
            log.warn("RDAP: no age found for domain={}", domain);
        }

        return age;
    }

    // ─────────────────────────────────────────────────────────────────────────
    private Integer httpGet(String urlStr) {
        try {
            URL url = URI.create(urlStr).toURL();
            HttpURLConnection conn = (HttpURLConnection) url.openConnection();
            conn.setRequestMethod("GET");
            conn.setRequestProperty("Accept", "application/rdap+json, application/json");
            conn.setConnectTimeout(TIMEOUT_MS);
            conn.setReadTimeout(TIMEOUT_MS);

            int status = conn.getResponseCode();
            if (status != 200) {
                log.debug("RDAP {} returned HTTP {}", urlStr, status);
                conn.disconnect();
                return null;
            }

            String body;
            try (BufferedReader br = new BufferedReader(
                    new InputStreamReader(conn.getInputStream()))) {
                body = br.lines().collect(Collectors.joining());
            }
            conn.disconnect();

            JsonNode root   = om.readTree(body);
            JsonNode events = root.path("events");
            if (!events.isArray()) return null;

            for (JsonNode ev : events) {
                if ("registration".equalsIgnoreCase(ev.path("eventAction").asText())) {
                    String dateStr = ev.path("eventDate").asText("");
                    if (dateStr.length() >= 10) {
                        LocalDate reg = LocalDate.parse(dateStr.substring(0, 10));
                        return (int) Math.max(0, ChronoUnit.DAYS.between(reg, LocalDate.now()));
                    }
                }
            }

        } catch (Exception e) {
            log.debug("RDAP httpGet({}) failed: {}", urlStr, e.getMessage());
        }
        return null;
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Cache helpers
    // ─────────────────────────────────────────────────────────────────────────
    private Integer readCache(String key) {
        try {
            var opt = cacheRepository.findById(key);
            if (opt.isPresent()) {
                UrlAnalysisCacheEntity e = opt.get();
                if (e.getExpiresAt() != null && e.getExpiresAt().isAfter(LocalDateTime.now())) {
                    JsonNode n = om.readTree(e.getVtResult());
                    if (n.has("ageDays") && !n.get("ageDays").isNull()) {
                        return n.get("ageDays").asInt();
                    }
                }
            }
        } catch (Exception e) {
            log.debug("RDAP cache read: {}", e.getMessage());
        }
        return null;
    }

    private void saveCache(String key, String domain, int ageDays) {
        try {
            cacheRepository.save(UrlAnalysisCacheEntity.builder()
                .urlHash(key)
                .url(domain)
                .vtResult("{\"ageDays\":" + ageDays + "}")
                .cachedAt(LocalDateTime.now())
                .expiresAt(LocalDateTime.now().plusDays(CACHE_TTL_DAYS))
                .build());
        } catch (Exception e) {
            log.debug("RDAP cache save: {}", e.getMessage());
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Domain helpers
    // ─────────────────────────────────────────────────────────────────────────
    private String extractRegistrableDomain(String urlStr) {
        if (urlStr == null || urlStr.isBlank()) return null;
        try {
            String norm = urlStr.startsWith("http") ? urlStr : "https://" + urlStr;
            URI    uri  = URI.create(norm);
            String host = uri.getHost();
            if (host == null) return null;
            host = host.toLowerCase().replaceFirst("^www\\.", "");
            String[] parts = host.split("\\.");
            if (parts.length < 2) return host;
            return parts[parts.length - 2] + "." + parts[parts.length - 1];
        } catch (Exception e) {
            log.debug("RDAP extractDomain url='{}': {}", urlStr, e.getMessage());
            return null;
        }
    }

    private String tldOf(String domain) {
        String[] p = domain.split("\\.");
        return p[p.length - 1];
    }

    private String sldOf(String domain) {
        String[] p = domain.split("\\.");
        return p.length >= 2 ? p[p.length - 2] : domain;
    }
}
