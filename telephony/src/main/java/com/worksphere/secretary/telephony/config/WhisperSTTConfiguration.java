package com.worksphere.secretary.telephony.config;

import com.worksphere.secretary.telephony.domain.service.SpeechToTextService;
import com.worksphere.secretary.telephony.infrastructure.whisper.MulawToWavConverter;
import com.worksphere.secretary.telephony.infrastructure.whisper.WhisperRestClient;
import com.worksphere.secretary.telephony.infrastructure.whisper.WhisperSpeechToTextService;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.restclient.RestTemplateBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestTemplate;

/**
 * Configuration for Whisper STT provider (local Speaches / faster-whisper Docker service).
 * Active when voice.stt.provider=whisper.
 */
@Configuration
@ConditionalOnProperty(name = "voice.stt.provider", havingValue = "whisper")
@EnableConfigurationProperties(WhisperSTTProperties.class)
public class WhisperSTTConfiguration {

    @Bean
    public RestTemplate whisperRestTemplate(RestTemplateBuilder restTemplateBuilder, WhisperSTTProperties properties) {
        return restTemplateBuilder
                .connectTimeout(properties.requestTimeout())
                .readTimeout(properties.requestTimeout())
                .build();
    }

    @Bean
    public MulawToWavConverter mulawToWavConverter() {
        return new MulawToWavConverter();
    }

    @Bean
    public WhisperRestClient whisperRestClient(RestTemplate whisperRestTemplate, WhisperSTTProperties properties) {
        return new WhisperRestClient(whisperRestTemplate, properties);
    }

    @Bean
    public SpeechToTextService speechToTextService(
            WhisperRestClient whisperRestClient,
            MulawToWavConverter mulawToWavConverter,
            WhisperSTTProperties properties
    ) {
        return new WhisperSpeechToTextService(whisperRestClient, mulawToWavConverter, properties);
    }
}
