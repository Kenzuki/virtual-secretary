package com.worksphere.secretary.telephony.config;

import com.worksphere.secretary.telephony.application.AudioBufferManager;
import com.worksphere.secretary.telephony.application.SpeechSynthesisService;
import com.worksphere.secretary.telephony.domain.service.TextToSpeechService;
import com.worksphere.secretary.telephony.infrastructure.piper.AudioFormatConverter;
import com.worksphere.secretary.telephony.infrastructure.piper.PiperRestClient;
import com.worksphere.secretary.telephony.infrastructure.piper.PiperTextToSpeechService;
import com.worksphere.secretary.tenant.application.TenantService;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.restclient.RestTemplateBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestTemplate;

/**
 * Configuration for Piper TTS provider (local Docker-based).
 * Active when voice.tts.provider=piper.
 */
@Configuration
@ConditionalOnProperty(name = "voice.tts.provider", havingValue = "piper")
@EnableConfigurationProperties(PiperTTSProperties.class)
public class PiperTTSConfiguration {

    @Bean
    public RestTemplate piperRestTemplate(RestTemplateBuilder restTemplateBuilder, PiperTTSProperties properties) {
        return restTemplateBuilder
                .connectTimeout(properties.requestTimeout())
                .readTimeout(properties.requestTimeout())
                .build();
    }

    @Bean
    public AudioFormatConverter audioFormatConverter() {
        return new AudioFormatConverter();
    }

    @Bean
    public PiperRestClient piperRestClient(RestTemplate piperRestTemplate, PiperTTSProperties properties) {
        return new PiperRestClient(piperRestTemplate, properties);
    }

    @Bean
    public TextToSpeechService textToSpeechService(
            PiperRestClient piperRestClient,
            AudioBufferManager audioBufferManager,
            AudioFormatConverter audioFormatConverter
    ) {
        return new PiperTextToSpeechService(piperRestClient, audioBufferManager, audioFormatConverter);
    }

    @Bean
    public TTSProviderProperties ttsProviderProperties(PiperTTSProperties properties) {
        return properties;
    }

    @Bean
    public SpeechSynthesisService speechSynthesisService(
            TextToSpeechService textToSpeechService,
            TenantService tenantService,
            TTSProviderProperties ttsProviderProperties
    ) {
        return new SpeechSynthesisService(textToSpeechService, tenantService, ttsProviderProperties);
    }
}
