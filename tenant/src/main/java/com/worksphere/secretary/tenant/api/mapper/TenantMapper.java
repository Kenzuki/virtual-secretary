package com.worksphere.secretary.tenant.api.mapper;

import com.worksphere.secretary.tenant.api.dto.*;
import com.worksphere.secretary.tenant.domain.*;
import org.mapstruct.*;

import java.util.UUID;

/**
 * MapStruct mapper for converting between domain entities and DTOs.
 */
@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.WARN)
public interface TenantMapper {

    // TenantConfiguration mappings
    @Mapping(target = "id", source = "id", qualifiedByName = "uuidToString")
    TenantConfigurationResponse toResponse(TenantConfiguration tenant);

    @Mapping(target = "timezone", ignore = true)
    @Mapping(target = "defaultSlotIntervalMinutes", ignore = true)
    @Mapping(target = "businessHours", ignore = true)
    @Mapping(target = "services", ignore = true)
    @Mapping(target = "activeServices", ignore = true)
    @Mapping(target = "domainEvents", ignore = true)
    TenantConfiguration toEntity(TenantConfigurationRequest request);

    // BusinessHours mappings
    @Mapping(target = "id", source = "id", qualifiedByName = "uuidToString")
    BusinessHoursResponse toResponse(BusinessHours businessHours);

    @SuppressWarnings("unused")
    default BusinessHours toEntity(BusinessHoursRequest request, UUID tenantId) {
        if (request == null) {
            return null;
        }
        if (request.closed()) {
            return BusinessHours.closed(tenantId, request.dayOfWeek());
        }
        return new BusinessHours(
                tenantId,
                request.dayOfWeek(),
                request.openTime(),
                request.closeTime()
        );
    }

    // ServiceDefinition mappings
    @Mapping(target = "id", source = "id", qualifiedByName = "uuidToString")
    ServiceDefinitionResponse toResponse(ServiceDefinition service);

    default ServiceDefinition toEntity(ServiceDefinitionRequest request, UUID tenantId) {
        if (request == null) {
            return null;
        }
        return new ServiceDefinition(
                tenantId,
                request.name(),
                request.description(),
                request.durationMinutes(),
                request.price(),
                request.active()
        );
    }

    // CalendarIntegration mappings
    CalendarIntegrationResponse toCalendarResponse(CalendarIntegration calendarIntegration);

    default CalendarIntegration toEntity(CalendarIntegrationDto dto) {
        if (dto == null) {
            return null;
        }
        return new CalendarIntegration(
                dto.provider(),
                dto.calendarId(),
                dto.refreshToken(),
                dto.enabled()
        );
    }

    // EscalationPolicy mappings
    EscalationPolicyDto toDto(EscalationPolicy escalationPolicy);

    default EscalationPolicy toEntity(EscalationPolicyDto dto) {
        if (dto == null) {
            return null;
        }
        return new EscalationPolicy(
                dto.strategy(),
                dto.transferNumber(),
                dto.voicemailGreeting(),
                dto.enabled()
        );
    }

    @Mapping(target = "id", source = "id", qualifiedByName = "uuidToString")
    TenantSummaryResponse toSummaryResponse(TenantConfiguration tenant);

    // Helper methods
    @Named("uuidToString")
    default String uuidToString(UUID uuid) {
        return uuid != null ? uuid.toString() : null;
    }
}