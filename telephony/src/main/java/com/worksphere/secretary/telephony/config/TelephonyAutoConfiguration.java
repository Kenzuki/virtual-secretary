package com.worksphere.secretary.telephony.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.aop.interceptor.AsyncUncaughtExceptionHandler;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.persistence.autoconfigure.EntityScan;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.scheduling.annotation.AsyncConfigurer;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.util.concurrent.Executor;
import java.util.concurrent.ThreadPoolExecutor;

/**
 * Auto-configuration for the telephony module.
 * <p>
 * This configuration:
 * - Enables component scanning for telephony services
 * - Enables JPA repositories
 * - Enables Twilio configuration properties
 * - Enables async processing for webhook callbacks
 * - Configures custom thread pool for async execution
 */
@Configuration
@ComponentScan(basePackages = "com.worksphere.secretary.telephony")
@EntityScan(basePackages = "com.worksphere.secretary.telephony.domain")
@EnableJpaRepositories(basePackages = "com.worksphere.secretary.telephony.repository")
@EnableConfigurationProperties(TwilioProperties.class)
@EnableAsync
public class TelephonyAutoConfiguration implements AsyncConfigurer {

    private static final Logger log = LoggerFactory.getLogger(TelephonyAutoConfiguration.class);

    @Value("${voice.async.core-pool-size:20}")
    private int corePoolSize;

    @Value("${voice.async.max-pool-size:50}")
    private int maxPoolSize;

    @Value("${voice.async.queue-capacity:100}")
    private int queueCapacity;

    @Override
    public Executor getAsyncExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(corePoolSize);
        executor.setMaxPoolSize(maxPoolSize);
        executor.setQueueCapacity(queueCapacity);
        executor.setThreadNamePrefix("voice-async-");
        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.setAwaitTerminationSeconds(30);
        executor.setRejectedExecutionHandler(new ThreadPoolExecutor.CallerRunsPolicy());
        executor.setTaskDecorator(new TenantContextTaskDecorator());
        executor.initialize();
        log.info("Configured async executor: corePoolSize={}, maxPoolSize={}, queueCapacity={}",
                corePoolSize, maxPoolSize, queueCapacity);
        return executor;
    }

    @Override
    public AsyncUncaughtExceptionHandler getAsyncUncaughtExceptionHandler() {
        return (ex, method, params) ->
                log.error("Async execution error in method: {} with params: {}", method.getName(), params, ex);
    }
}
