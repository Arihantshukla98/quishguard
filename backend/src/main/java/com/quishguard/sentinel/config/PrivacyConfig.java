package com.quishguard.sentinel.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * Privacy configuration — zero data retention, audit log, offline mode.
 * Required for IEEE reviewer compliance section.
 */
@Component
@ConfigurationProperties(prefix = "privacy")
@Data
public class PrivacyConfig {
    /** If true, no screenshots are ever stored to disk */
    private boolean zeroDataRetention = true;
    /** If true, all screen capture events are logged to audit_log table */
    private boolean auditLogEnabled = true;
    /** If true, all external API calls (GSB, VT, RDAP) are disabled */
    private boolean offlineMode = false;
}
