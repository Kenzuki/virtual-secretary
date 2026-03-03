package com.worksphere.secretary.conversation.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.persistence.autoconfigure.EntityScan;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;

import java.time.Clock;

@Configuration
@ComponentScan("com.worksphere.secretary.conversation")
@EntityScan(basePackages = "com.worksphere.secretary.conversation.domain")
@EnableJpaRepositories(basePackages = "com.worksphere.secretary.conversation.repository")
@EnableConfigurationProperties(ConversationMessageProperties.class)
public class ConversationAutoConfiguration {

    @Bean
    public Clock clock() {
        return Clock.systemDefaultZone();
    }
}
