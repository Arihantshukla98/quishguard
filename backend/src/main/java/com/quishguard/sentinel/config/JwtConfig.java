package com.quishguard.sentinel.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * JWT configuration properties — JJWT 0.12.x compatible.
 */
@Component
@ConfigurationProperties(prefix = "jwt")
@Data
public class JwtConfig {
    private String secret;
    private long accessTokenExpiryMs = 900000L;    // 15 minutes
    private long refreshTokenExpiryMs = 604800000L; // 7 days
}
