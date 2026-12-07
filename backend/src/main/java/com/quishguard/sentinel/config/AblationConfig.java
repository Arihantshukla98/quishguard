package com.quishguard.sentinel.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * Ablation study configuration — toggle individual detection components.
 * Used by AblationService to run 5 configs per URL.
 */
@Component
@ConfigurationProperties(prefix = "ablation")
@Data
public class AblationConfig {
    private boolean heuristicsEnabled = true;
    private boolean mlEnabled = true;
    private boolean externalApisEnabled = true;
    private String activeConfig = "FULL_SYSTEM";
}
