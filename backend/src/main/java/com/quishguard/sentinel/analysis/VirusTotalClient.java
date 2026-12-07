package com.quishguard.sentinel.analysis;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;

import java.time.Duration;
import java.util.Map;

/**
 * VirusTotal API v3 client.
 * Checks URL reputation against 70+ AV engines.
 */
@Component
public class VirusTotalClient {

    private static final Logger log = LoggerFactory.getLogger(VirusTotalClient.class);

    @Value("${api.virustotal-key:NOT_SET}")
    private String apiKey;

    private final WebClient webClient;

    public VirusTotalClient(WebClient.Builder webClientBuilder) {
        this.webClient = webClientBuilder.build();
    }

    /**
     * Check URL against VirusTotal.
     * @return summary like "3/70 malicious" or "VT_UNAVAILABLE"
     */
    public String check(String url) {
        if ("NOT_SET".equals(apiKey) || apiKey == null) {
            return "VT_UNAVAILABLE";
        }
        try {
            String urlId = java.util.Base64.getUrlEncoder()
                .withoutPadding()
                .encodeToString(url.getBytes());

            Map<?, ?> response = webClient.get()
                .uri("https://www.virustotal.com/api/v3/urls/" + urlId)
                .header("x-apikey", apiKey)
                .retrieve()
                .bodyToMono(Map.class)
                .timeout(Duration.ofSeconds(8))
                .block();

            if (response != null) {
                @SuppressWarnings("unchecked")
                Map<String, Object> data = (Map<String, Object>) response.get("data");
                if (data != null) {
                    @SuppressWarnings("unchecked")
                    Map<String, Object> attributes = (Map<String, Object>) data.get("attributes");
                    if (attributes != null) {
                        @SuppressWarnings("unchecked")
                        Map<String, Object> stats = (Map<String, Object>) attributes.get("last_analysis_stats");
                        if (stats != null) {
                            int malicious = ((Number) stats.getOrDefault("malicious", 0)).intValue();
                            int total = malicious
                                + ((Number) stats.getOrDefault("harmless", 0)).intValue()
                                + ((Number) stats.getOrDefault("suspicious", 0)).intValue()
                                + ((Number) stats.getOrDefault("undetected", 0)).intValue();
                            return malicious + "/" + total + " malicious";
                        }
                    }
                }
            }
            return "0/0 malicious";

        } catch (Exception e) {
            log.debug("VT check failed for {}: {}", url, e.getMessage());
            return "VT_UNAVAILABLE";
        }
    }

    public static int extractMaliciousCount(String vtSummary) {
        if (vtSummary == null || vtSummary.startsWith("VT_")) return 0;
        try {
            return Integer.parseInt(vtSummary.split("/")[0].trim());
        } catch (Exception e) {
            return 0;
        }
    }
}
