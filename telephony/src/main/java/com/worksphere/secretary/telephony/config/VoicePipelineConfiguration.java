package com.worksphere.secretary.telephony.config;

import com.worksphere.secretary.telephony.application.VoicePipelineProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;

/**
 * Configuration for the voice processing pipeline.
 * <p>
 * Enables:
 * - Voice pipeline configuration properties
 * - Async event processing for pipeline events
 * <p>
 * Stage 8.3: Voice Pipeline Configuration
 */
@Configuration
@EnableConfigurationProperties(VoicePipelineProperties.class)
@EnableAsync
public class VoicePipelineConfiguration {
    // Configuration bean - no additional beans needed
    // Components are auto-configured via @Service and @Component annotations
}
