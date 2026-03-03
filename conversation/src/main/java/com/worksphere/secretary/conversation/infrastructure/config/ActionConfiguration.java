package com.worksphere.secretary.conversation.infrastructure.config;

import com.worksphere.secretary.booking.application.BookingApplicationService;
import com.worksphere.secretary.booking.infrastructure.security.BlindIndexService;
import com.worksphere.secretary.booking.repository.CustomerRepository;
import com.worksphere.secretary.conversation.config.ConversationMessageProperties;
import com.worksphere.secretary.conversation.domain.action.ActionExecutor;
import com.worksphere.secretary.conversation.domain.action.impl.CheckAvailabilityAction;
import com.worksphere.secretary.conversation.domain.action.impl.CreateBookingAction;
import com.worksphere.secretary.conversation.domain.action.impl.LookupFAQAction;
import com.worksphere.secretary.conversation.domain.action.impl.TransferHumanAction;
import com.worksphere.secretary.conversation.domain.service.ActionOrchestrationService;
import com.worksphere.secretary.integration.domain.calendar.CalendarIntegration;
import com.worksphere.secretary.knowledge.domain.EmbeddingService;
import com.worksphere.secretary.knowledge.domain.KnowledgeSearchService;
import com.worksphere.secretary.tenant.application.TenantService;
import com.worksphere.secretary.tenant.infrastructure.persistence.ServiceRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

/**
 * Spring configuration for Action Framework.
 * <p>
 * This configuration:
 * - Creates action implementations with their dependencies
 * - Registers actions in the ActionExecutor
 * - Makes the ActionExecutor available as a Spring bean
 * <p>
 * All actions are automatically registered when the application starts.
 */
@Configuration
public class ActionConfiguration {

    private static final Logger logger = LoggerFactory.getLogger(ActionConfiguration.class);

    @Value("${conversation.action.timeout-seconds:30}")
    private long actionTimeoutSeconds;

    /**
     * Creates the TransferHumanAction bean.
     */
    @Bean
    public TransferHumanAction transferHumanAction() {
        logger.info("Initializing TransferHumanAction");
        return new TransferHumanAction();
    }

    /**
     * Creates the LookupFAQAction bean.
     */
    @Bean
    public LookupFAQAction lookupFAQAction(
            KnowledgeSearchService knowledgeSearchService,
            EmbeddingService embeddingService,
            ConversationMessageProperties messages
    ) {
        logger.info("Initializing LookupFAQAction");
        return new LookupFAQAction(knowledgeSearchService, embeddingService, messages);
    }

    /**
     * Creates the CheckAvailabilityAction bean.
     */
    @Bean
    public CheckAvailabilityAction checkAvailabilityAction(
            CalendarIntegration calendarIntegration,
            ServiceRepository serviceRepository,
            TenantService tenantService
    ) {
        logger.info("Initializing CheckAvailabilityAction");
        return new CheckAvailabilityAction(calendarIntegration, serviceRepository, tenantService);
    }

    /**
     * Creates the CreateBookingAction bean.
     */
    @Bean
    public CreateBookingAction createBookingAction(
            BookingApplicationService bookingService,
            CustomerRepository customerRepository,
            ServiceRepository serviceRepository,
            BlindIndexService blindIndexService
    ) {
        logger.info("Initializing CreateBookingAction");
        return new CreateBookingAction(bookingService, customerRepository, serviceRepository, blindIndexService);
    }

    /**
     * Creates and configures the ActionExecutor with all available actions.
     * <p>
     * The ActionExecutor is initialized with all action implementations
     * registered in this configuration.
     *
     * @param transferHumanAction      the transfer to human action
     * @param lookupFAQAction          the FAQ lookup action
     * @param checkAvailabilityAction  the availability check action
     * @param createBookingAction      the create booking action
     * @return configured ActionExecutor
     */
    @Bean
    public ActionExecutor actionExecutor(
        TransferHumanAction transferHumanAction,
        LookupFAQAction lookupFAQAction,
        CheckAvailabilityAction checkAvailabilityAction,
        CreateBookingAction createBookingAction
    ) {
        logger.info("Initializing ActionExecutor with all actions");

        List<com.worksphere.secretary.conversation.domain.action.Action<?>> actions = List.of(
            transferHumanAction,
            lookupFAQAction,
            checkAvailabilityAction,
            createBookingAction
        );

        ActionExecutor executor = new ActionExecutor(actions, actionTimeoutSeconds);

        logger.info("ActionExecutor initialized with {} actions: {}",
            executor.getActionCount(),
            executor.getRegisteredActionNames());

        return executor;
    }

    /**
     * Creates the ActionOrchestrationService bean.
     * <p>
     * This service bridges the ConversationOrchestrator and ActionExecutor,
     * translating orchestration decisions into action executions.
     *
     * @param actionExecutor the action executor
     * @return configured ActionOrchestrationService
     */
    @Bean
    public ActionOrchestrationService actionOrchestrationService(ActionExecutor actionExecutor) {
        logger.info("Initializing ActionOrchestrationService");
        return new ActionOrchestrationService(actionExecutor);
    }
}
