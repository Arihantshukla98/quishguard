package com.quishguard.sentinel.config;

import io.github.bucket4j.Bandwidth;
import io.github.bucket4j.Bucket;
import io.github.bucket4j.Refill;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Duration;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Rate limiting configuration using Bucket4j 8.10.x.
 * In-memory only (no Redis for Phase 1) — ConcurrentHashMap.
 *
 * Limits:
 *   Anonymous (IP key): 5 scans/hour
 *   Authenticated (userId key): 20 scans/hour
 *   Login (IP key): 10 attempts/15 minutes
 */
@Configuration
public class RateLimitConfig {

    @Bean(name = "scanBuckets")
    public ConcurrentHashMap<String, Bucket> scanBuckets() {
        return new ConcurrentHashMap<>();
    }

    @Bean(name = "loginBuckets")
    public ConcurrentHashMap<String, Bucket> loginBuckets() {
        return new ConcurrentHashMap<>();
    }

    /**
     * Create a bucket for anonymous users: 5 scans per hour.
     */
    public static Bucket createAnonymousBucket() {
        Bandwidth limit = Bandwidth.classic(5, Refill.intervally(5, Duration.ofHours(1)));
        return Bucket.builder().addLimit(limit).build();
    }

    /**
     * Create a bucket for authenticated users: 20 scans per hour.
     */
    public static Bucket createAuthenticatedBucket() {
        Bandwidth limit = Bandwidth.classic(20, Refill.intervally(20, Duration.ofHours(1)));
        return Bucket.builder().addLimit(limit).build();
    }

    /**
     * Create a bucket for login attempts: 10 attempts per 15 minutes.
     */
    public static Bucket createLoginBucket() {
        Bandwidth limit = Bandwidth.classic(10, Refill.intervally(10, Duration.ofMinutes(15)));
        return Bucket.builder().addLimit(limit).build();
    }
}
