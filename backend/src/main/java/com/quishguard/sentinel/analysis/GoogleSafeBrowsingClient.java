package com.quishguard.sentinel.analysis;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;

import java.time.Duration;
import java.util.List;
import java.util.Map;

/**
 * Google Safe Browsing API v4 client.
 * Caches results for 24 hours to minimize API quota usage.
 */
@Component
public class GoogleSafeBrowsingClient {

    private static final Logger log = LoggerFactory.getLogger(GoogleSafeBrowsingClient.class);
    private static final String GSB_URL = "https://safebrowsing.googleapis.com/v4/threatMatches:find";

    @Value("${api.google-safe-browsing-key:NOT_SET}")
    private String apiKey;

    private final WebClient webClient;

    public GoogleSafeBrowsingClient(WebClient.Builder webClientBuilder) {
        this.webClient = webClientBuilder.build();
    }

    /**
     * Check URL against Google Safe Browsing.
     * @return "MALICIOUS", "SAFE", or "GSB_UNAVAILABLE"
     */
    public String check(String url) {
        if ("NOT_SET".equals(apiKey) || apiKey == null) {
            return "GSB_UNAVAILABLE";
        }
        try {
            Map<String, Object> requestBody = Map.of(
                "client", Map.of("clientId", "quishguard", "clientVersion", "1.0"),
                "threatInfo", Map.of(
                    "threatTypes", List.of("MALWARE", "SOCIAL_ENGINEERING", "UNWANTED_SOFTWARE"),
                    "platformTypes", List.of("ANY_PLATFORM"),
                    "threatEntryTypes", List.of("URL"),
                    "threatEntries", List.of(Map.of("url", url))
                )
            );

            Map<?, ?> response = webClient.post()
                .uri(GSB_URL + "?key=" + apiKey)
                .bodyValue(requestBody)
                .retrieve()
                .bodyToMono(Map.class)
                .timeout(Duration.ofSeconds(5))
                .block();

            if (response != null && response.containsKey("matches")) {
                return "MALICIOUS";
            }
            return "SAFE";

        } catch (Exception e) {
            log.debug("GSB check failed for {}: {}", url, e.getMessage());
            return "GSB_UNAVAILABLE";
        }
    }
}
