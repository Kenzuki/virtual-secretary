package com.worksphere.secretary.integration.application;

import com.worksphere.secretary.domain.common.TenantId;
import com.worksphere.secretary.domain.core.Result;
import com.worksphere.secretary.integration.domain.CalendarProvider;
import com.worksphere.secretary.integration.domain.calendar.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Application service facade for calendar operations.
 * Orchestrates calendar operations across different providers (Google, Microsoft, Outlook).
 */
@Service
public class CalendarApplicationService {

    private static final Logger logger = LoggerFactory.getLogger(CalendarApplicationService.class);

    private final Map<CalendarProvider, CalendarIntegration> integrations;
    private final OAuthTokenService tokenService;

    public CalendarApplicationService(
            List<CalendarIntegration> integrationList,
            OAuthTokenService tokenService
    ) {
        this.tokenService = tokenService;
        // Auto-detect available providers via Spring injection
        this.integrations = detectProviders(integrationList);

        logger.info("Initialized CalendarApplicationService with providers: {}",
            integrations.keySet());
    }

    public Result<AvailabilityResult> checkAvailability(
            TenantId tenantId,
            CalendarProvider provider,
            Instant startTime,
            Instant endTime
    ) {
        return withProvider(tenantId, provider, integration ->
            integration.checkAvailability(tenantId, startTime, endTime)
        );
    }

    public Result<CalendarEvent> createEvent(
            TenantId tenantId,
            CalendarProvider provider,
            CreateEventRequest request
    ) {
        return withProvider(tenantId, provider, integration ->
            integration.createEvent(tenantId, request)
        );
    }

    public Result<CalendarEvent> updateEvent(
            TenantId tenantId,
            CalendarProvider provider,
            String eventId,
            UpdateEventRequest request
    ) {
        return withProvider(tenantId, provider, integration ->
            integration.updateEvent(tenantId, eventId, request)
        );
    }

    public Result<Void> deleteEvent(
            TenantId tenantId,
            CalendarProvider provider,
            String eventId
    ) {
        return withProvider(tenantId, provider, integration ->
            integration.deleteEvent(tenantId, eventId)
        );
    }

    public Result<CalendarEvent> getEvent(
            TenantId tenantId,
            CalendarProvider provider,
            String eventId
    ) {
        return withProvider(tenantId, provider, integration ->
            integration.getEvent(tenantId, eventId)
        );
    }

    public Result<List<CalendarEvent>> listEvents(
            TenantId tenantId,
            CalendarProvider provider,
            Instant startTime,
            Instant endTime
    ) {
        return withProvider(tenantId, provider, integration ->
            integration.listEvents(tenantId, startTime, endTime)
        );
    }

    /**
     * Executes a calendar operation with the appropriate provider.
     * Verifies OAuth connection before delegating to the implementation.
     */
    private <T> Result<T> withProvider(
            TenantId tenantId,
            CalendarProvider provider,
            Function<CalendarIntegration, Result<T>> operation
    ) {
        // Verify provider is supported
        CalendarIntegration integration = integrations.get(provider);
        if (integration == null) {
            logger.error("Provider {} is not supported or not available", provider);
            return Result.failure("Calendar provider not supported: " + provider);
        }

        // Verify OAuth connection exists
        if (!tokenService.hasActiveConnection(tenantId, provider)) {
            logger.warn("No active connection for tenant={}, provider={}", tenantId, provider);
            return Result.failure("Calendar not connected. Please authorize access first.");
        }

        // Delegate to the provider implementation
        return operation.apply(integration);
    }

    /**
     * Auto-detects available calendar providers from injected implementations.
     * Currently supports GOOGLE_CALENDAR, with future support for MICROSOFT_365 and OUTLOOK.
     */
    private Map<CalendarProvider, CalendarIntegration> detectProviders(
            List<CalendarIntegration> integrationList
    ) {
        return integrationList.stream()
            .collect(Collectors.toMap(
                this::identifyProvider,
                Function.identity()
            ));
    }

    /**
     * Identifies the provider type from the implementation class name.
     */
    private CalendarProvider identifyProvider(CalendarIntegration integration) {
        String className = integration.getClass().getSimpleName();

        if (className.contains("Google")) {
            return CalendarProvider.GOOGLE_CALENDAR;
        } else if (className.contains("Microsoft") || className.contains("365")) {
            return CalendarProvider.MICROSOFT_365;
        } else if (className.contains("Outlook")) {
            return CalendarProvider.OUTLOOK;
        }

        throw new IllegalArgumentException(
            "Cannot identify provider for integration: " + className
        );
    }
}
