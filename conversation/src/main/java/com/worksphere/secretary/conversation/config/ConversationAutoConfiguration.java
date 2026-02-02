package com.worksphere.secretary.conversation.config;

import org.springframework.boot.persistence.autoconfigure.EntityScan;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;

@Configuration
@ComponentScan("com.worksphere.secretary.conversation")
@EntityScan(basePackages = "com.worksphere.secretary.conversation.domain")
@EnableJpaRepositories(basePackages = "com.worksphere.secretary.conversation.repository")
public class ConversationAutoConfiguration {
}
