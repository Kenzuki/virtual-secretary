package com.worksphere.secretary.telephony.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.worksphere.secretary.telephony.domain.service.SpeechToTextService;
import com.worksphere.secretary.telephony.infrastructure.agentcli.AgentCliStreamingSpeechToTextService;
import com.worksphere.secretary.telephony.infrastructure.whisper.MulawToWavConverter;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Configuration for agent-cli WebSocket streaming STT provider.
 * Active when voice.stt.provider=agent-cli.
 */
@Configuration
@ConditionalOnProperty(name = "voice.stt.provider", havingValue = "agent-cli")
@EnableConfigurationProperties(AgentCliSTTProperties.class)
public class AgentCliSTTConfiguration {

    @Bean
    public MulawToWavConverter mulawToWavConverter() {
        return new MulawToWavConverter();
    }

    @Bean
    public SpeechToTextService speechToTextService(
            AgentCliSTTProperties props,
            MulawToWavConverter converter,
            ObjectMapper objectMapper) {
        return new AgentCliStreamingSpeechToTextService(props, converter, objectMapper);
    }
}
