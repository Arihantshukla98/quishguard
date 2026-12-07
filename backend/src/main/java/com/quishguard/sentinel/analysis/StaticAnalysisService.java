package com.quishguard.sentinel.analysis;

import org.springframework.stereotype.Service;

import javax.net.ssl.HttpsURLConnection;
import java.net.URI;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Static heuristic URL analysis — Layer 1 scoring.
 * 9 checks as specified in paper Section IV.
 * Returns List<String> flag names and integer score 0-100.
 */
@Service
public class StaticAnalysisService {

    private static final Set<String> SUSPICIOUS_TLDS = Set.of(
        ".xyz", ".tk", ".top", ".club", ".gq", ".ml", ".cf", ".ga",
        ".work", ".link", ".buzz", ".icu"
    );

    private static final Set<String> PHISHING_KEYWORDS = Set.of(
        "login", "verify", "secure", "account", "update", "banking", "signin",
        "password", "credential", "confirm", "authenticate", "reset", "webscr"
    );

    private static final Set<String> BRAND_NAMES = Set.of(
        "paypal", "google", "amazon", "microsoft", "apple",
        "facebook", "instagram", "netflix", "spotify", "linkedin"
    );

    // Score weights per flag
    private static final int SCORE_SUSPICIOUS_TLD        = 20;
    private static final int SCORE_IP_AS_HOSTNAME         = 30;
    private static final int SCORE_LOOKALIKE_DOMAIN       = 35;
    private static final int SCORE_PUNYCODE_DETECTED      = 25;
    private static final int SCORE_EXCESSIVE_SUBDOMAINS   = 15;
    private static final int SCORE_PHISHING_KEYWORD       = 20;
    private static final int SCORE_HIGH_ENTROPY           = 15;
    private static final int SCORE_SUSPICIOUS_URL_LENGTH  = 10;
    private static final int SCORE_SSL_INVALID            = 15;

    /**
     * Analyze URL and return list of triggered flag names.
     */
    public List<String> analyzeFlags(String urlString) {
        List<String> flags = new ArrayList<>();

        URI uri;
        try {
            uri = URI.create(urlString);
        } catch (Exception e) {
            flags.add("MALFORMED_URL");
            return flags;
        }

        String host = uri.getHost();
        if (host == null) {
            flags.add("MALFORMED_URL");
            return flags;
        }
        host = host.toLowerCase();

        String fullUrl = urlString.toLowerCase();
        String path = uri.getPath() != null ? uri.getPath().toLowerCase() : "";
        String query = uri.getRawQuery() != null ? uri.getRawQuery().toLowerCase() : "";

        // 1. SUSPICIOUS_TLD
        final String finalHost = host;
        if (SUSPICIOUS_TLDS.stream().anyMatch(tld -> finalHost.endsWith(tld))) {
            flags.add("SUSPICIOUS_TLD");
        }

        // 2. IP_AS_HOSTNAME
        if (isIpAddress(host)) {
            flags.add("IP_AS_HOSTNAME");
        }

        // 3. LOOKALIKE_DOMAIN — Levenshtein distance (hand-implemented, no library)
        String domain = extractBaseDomain(host);
        for (String brand : BRAND_NAMES) {
            if (!domain.equals(brand) && levenshtein(domain, brand) <= 2) {
                flags.add("LOOKALIKE_DOMAIN");
                break;
            }
        }

        // 4. PUNYCODE_DETECTED
        if (host.contains("xn--")) {
            flags.add("PUNYCODE_DETECTED");
        }

        // 5. EXCESSIVE_SUBDOMAINS — subdomain depth > 3
        String[] parts = host.split("\\.");
        if (parts.length > 4) {  // e.g., a.b.c.example.com = 5 parts
            flags.add("EXCESSIVE_SUBDOMAINS");
        }

        // 6. PHISHING_KEYWORD — in path + query
        String pathAndQuery = path + " " + query;
        if (PHISHING_KEYWORDS.stream().anyMatch(pathAndQuery::contains)) {
            flags.add("PHISHING_KEYWORD");
        }

        // 7. HIGH_ENTROPY — Shannon entropy > 3.5 on domain
        if (shannonEntropy(domain) > 3.5) {
            flags.add("HIGH_ENTROPY");
        }

        // 8. SUSPICIOUS_URL_LENGTH — total URL length > 100
        if (urlString.length() > 100) {
            flags.add("SUSPICIOUS_URL_LENGTH");
        }

        // 9. SSL_INVALID — attempt HTTPS handshake with 5s timeout
        if (!checkSsl(urlString)) {
            flags.add("SSL_INVALID");
        }

        return flags;
    }

    /**
     * Compute static heuristic score (0-100) from flag list.
     */
    public int computeScore(List<String> flags) {
        int score = 0;
        for (String flag : flags) {
            score += switch (flag) {
                case "SUSPICIOUS_TLD"       -> SCORE_SUSPICIOUS_TLD;
                case "IP_AS_HOSTNAME"       -> SCORE_IP_AS_HOSTNAME;
                case "LOOKALIKE_DOMAIN"     -> SCORE_LOOKALIKE_DOMAIN;
                case "PUNYCODE_DETECTED"    -> SCORE_PUNYCODE_DETECTED;
                case "EXCESSIVE_SUBDOMAINS" -> SCORE_EXCESSIVE_SUBDOMAINS;
                case "PHISHING_KEYWORD"     -> SCORE_PHISHING_KEYWORD;
                case "HIGH_ENTROPY"         -> SCORE_HIGH_ENTROPY;
                case "SUSPICIOUS_URL_LENGTH"-> SCORE_SUSPICIOUS_URL_LENGTH;
                case "SSL_INVALID"          -> SCORE_SSL_INVALID;
                default                     -> 5;  // MALFORMED_URL and others
            };
        }
        return Math.min(score, 100);  // Cap at 100
    }

    // ====== Helper Methods ======

    /**
     * Check if host is an IP address (IPv4 or IPv6).
     * Regex: \d{1,3}\.\d{1,3}\.\d{1,3}\.\d{1,3} or contains ':'
     */
    private boolean isIpAddress(String host) {
        return host.matches("\\d{1,3}\\.\\d{1,3}\\.\\d{1,3}\\.\\d{1,3}")
            || host.contains(":");
    }

    /**
     * Extract base domain (last two parts) from hostname.
     * e.g., "login.paypa1.com" → "paypa1"
     */
    private String extractBaseDomain(String host) {
        String[] parts = host.split("\\.");
        if (parts.length >= 2) {
            return parts[parts.length - 2];
        }
        return host;
    }

    /**
     * Hand-implemented Levenshtein distance — no external library.
     * Used for lookalike domain detection.
     */
    public static int levenshtein(String a, String b) {
        int m = a.length(), n = b.length();
        int[][] dp = new int[m + 1][n + 1];
        for (int i = 0; i <= m; i++) dp[i][0] = i;
        for (int j = 0; j <= n; j++) dp[0][j] = j;
        for (int i = 1; i <= m; i++) {
            for (int j = 1; j <= n; j++) {
                if (a.charAt(i - 1) == b.charAt(j - 1)) {
                    dp[i][j] = dp[i - 1][j - 1];
                } else {
                    dp[i][j] = 1 + Math.min(dp[i - 1][j - 1],
                               Math.min(dp[i - 1][j], dp[i][j - 1]));
                }
            }
        }
        return dp[m][n];
    }

    /**
     * Shannon entropy — H = -sum(p_i * log2(p_i)) for each char frequency in domain.
     */
    public static double shannonEntropy(String s) {
        if (s == null || s.isEmpty()) return 0.0;
        int[] freq = new int[256];
        for (char c : s.toCharArray()) freq[c]++;
        double entropy = 0.0;
        int len = s.length();
        for (int f : freq) {
            if (f > 0) {
                double p = (double) f / len;
                entropy -= p * (Math.log(p) / Math.log(2));
            }
        }
        return entropy;
    }

    /**
     * Check SSL validity — attempt HTTPS handshake with 5s timeout.
     * Returns true if handshake succeeds, false on ANY exception.
     * NEVER throws.
     */
    private boolean checkSsl(String urlString) {
        if (!urlString.startsWith("https://")) return false;
        try {
            URL url = URI.create(urlString).toURL();
            HttpsURLConnection conn = (HttpsURLConnection) url.openConnection();
            conn.setConnectTimeout(5000);
            conn.setReadTimeout(5000);
            conn.connect();
            conn.getServerCertificates();  // Forces handshake
            conn.disconnect();
            return true;
        } catch (Exception e) {
            return false;  // ANY exception → SSL_INVALID
        }
    }
}
