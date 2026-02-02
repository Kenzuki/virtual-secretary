package com.worksphere.secretary.booking.infrastructure.outbox;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Lazy;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * Background processor for outbox messages.
 * Polls for pending messages and sends them to webhooks.
 */
@Component
public class OutboxProcessor {

    private static final Logger logger = LoggerFactory.getLogger(OutboxProcessor.class);
    private final OutboxMessageRepository repository;
    private final WebhookSender webhookSender;
    private final OutboxProcessor self;

    public OutboxProcessor(
            OutboxMessageRepository repository,
            WebhookSender webhookSender,
            @Lazy OutboxProcessor self) {
        this.repository = repository;
        this.webhookSender = webhookSender;
        this.self = self;
    }

    /**
     * Process pending outbox messages.
     * Runs every 10 seconds.
     */
    @Scheduled(fixedDelay = 10, timeUnit = TimeUnit.SECONDS)
    public void processPendingMessages() {
        List<OutboxMessage> messages = repository.findPendingMessages(Instant.now());

        if (!messages.isEmpty()) {
            logger.info("Processing {} pending outbox messages", messages.size());
        }

        for (OutboxMessage message : messages) {
            self.processMessage(message);
        }
    }

    /**
     * Clean up old processed messages.
     * Runs once per day.
     */
    @Scheduled(cron = "0 0 2 * * *") // 2 AM daily
    @Transactional
    public void cleanupOldMessages() {
        Instant thirtyDaysAgo = Instant.now().minus(30, java.time.temporal.ChronoUnit.DAYS);
        repository.deleteByStatusAndProcessedAtBefore(OutboxStatus.PROCESSED, thirtyDaysAgo);
        logger.info("Cleaned up outbox messages older than 30 days");
    }

    @Transactional
    protected void processMessage(OutboxMessage message) {
        try {
            message.markAsProcessing();
            repository.save(message);

            // Send webhook
            webhookSender.send(
                    message.getTenantId(),
                    message.getEventType(),
                    message.getPayload()
            );

            message.markAsProcessed();
            repository.save(message);

            logger.debug("Successfully processed outbox message: {}", message.getMessageId());
        } catch (Exception e) {
            logger.error("Failed to process outbox message: {}", message.getMessageId(), e);
            message.markAsFailed(e.getMessage());
            repository.save(message);
        }
    }
}
