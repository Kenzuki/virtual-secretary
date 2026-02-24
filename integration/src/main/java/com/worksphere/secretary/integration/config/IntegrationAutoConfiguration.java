package com.worksphere.secretary.integration.config;

import com.google.api.client.http.javanet.NetHttpTransport;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.persistence.autoconfigure.EntityScan;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestTemplate;

/**
 * Auto-configuration for the integration module.
 * Enables JPA repositories, component scanning, and OAuth2 client support.
 */
@Configuration
@ComponentScan(basePackages = "com.worksphere.secretary.integration")
@EntityScan(basePackages = {
    "com.worksphere.secretary.integration.domain",
    "com.worksphere.secretary.domain.common"
})
@EnableJpaRepositories(basePackages = "com.worksphere.secretary.integration.infrastructure.persistence")
@EnableConfigurationProperties({
    GoogleOAuthProperties.class,
    GoogleCalendarProperties.class
})
public class IntegrationAutoConfiguration {

    @Bean
    public RestTemplate googleOAuthRestTemplate() {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(5000);
        factory.setReadTimeout(10000);
        return new RestTemplate(factory);
    }

    @Bean
    public NetHttpTransport googleNetHttpTransport() {
        return new NetHttpTransport();
    }
}
