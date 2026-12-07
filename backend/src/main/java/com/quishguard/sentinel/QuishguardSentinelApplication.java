package com.quishguard.sentinel;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * QuishGuard Sentinel — Spring Boot 3.x entry point.
 * Real-Time QR Phishing Interception System.
 * IEEE Access / Undergraduate Conference Publication.
 * Authors: Bhavya Saini, Arihant Shukla, Abhay Kumar Sharma
 */
@SpringBootApplication
@EnableAsync
@EnableScheduling
public class QuishguardSentinelApplication {

    public static void main(String[] args) {
        SpringApplication.run(QuishguardSentinelApplication.class, args);
    }
}
