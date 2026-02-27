package com.worksphere.secretary.tenant.application;

import com.worksphere.secretary.domain.common.TenantId;
import com.worksphere.secretary.domain.core.Result;
import com.worksphere.secretary.tenant.domain.ServiceDefinition;
import com.worksphere.secretary.tenant.domain.TenantConfiguration;
import com.worksphere.secretary.tenant.infrastructure.persistence.TenantRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TenantServiceTest {

    @Mock
    private TenantRepository tenantRepository;

    private TenantService tenantService;

    private TenantId tenantId;
    private TenantConfiguration tenant;

    @BeforeEach
    void setUp() {
        tenantService = new TenantService(tenantRepository);
        tenantId = TenantId.generate();
        tenant = new TenantConfiguration(tenantId, "Acme Corp");
    }

    private void stubSave() {
        when(tenantRepository.save(any(TenantConfiguration.class))).thenAnswer(inv -> inv.getArgument(0));
    }

    @Test
    @DisplayName("createTenant should create and save TenantConfiguration")
    void createTenantShouldCreateAndSave() {
        stubSave();
        Result<TenantConfiguration> result = tenantService.createTenant("NewCorp");

        assertThat(result.isSuccess()).isTrue();
        assertThat(result.getValue()).isPresent();
        assertThat(result.getValue().get().getCompanyName()).isEqualTo("NewCorp");
        verify(tenantRepository).save(any(TenantConfiguration.class));
    }

    @Test
    @DisplayName("updateTenant should update and save when tenant exists")
    void updateTenantShouldUpdateWhenExists() {
        stubSave();
        when(tenantRepository.findById(tenantId.value())).thenReturn(Optional.of(tenant));
        TenantConfiguration updates = new TenantConfiguration(tenantId, "Updated Corp");

        Result<TenantConfiguration> result = tenantService.updateTenant(tenantId, updates);

        assertThat(result.isSuccess()).isTrue();
        verify(tenantRepository).save(tenant);
    }

    @Test
    @DisplayName("updateTenant should return failure when tenant not found")
    void updateTenantShouldReturnFailureWhenNotFound() {
        when(tenantRepository.findById(tenantId.value())).thenReturn(Optional.empty());
        TenantConfiguration updates = new TenantConfiguration(TenantId.generate(), "Updated");

        Result<TenantConfiguration> result = tenantService.updateTenant(tenantId, updates);

        assertThat(result.isFailure()).isTrue();
        assertThat(result.getError()).isPresent();
        assertThat(result.getError().get()).contains("not found");
    }

    @Test
    @DisplayName("setBusinessHours should update hours and save")
    void setBusinessHoursShouldUpdateAndSave() {
        stubSave();
        when(tenantRepository.findById(tenantId.value())).thenReturn(Optional.of(tenant));

        Result<TenantConfiguration> result = tenantService.setBusinessHours(
                tenantId, DayOfWeek.MONDAY, LocalTime.of(9, 0), LocalTime.of(17, 0)
        );

        assertThat(result.isSuccess()).isTrue();
        verify(tenantRepository).save(tenant);
    }

    @Test
    @DisplayName("setBusinessHours should return failure when tenant not found")
    void setBusinessHoursShouldReturnFailureWhenNotFound() {
        when(tenantRepository.findById(tenantId.value())).thenReturn(Optional.empty());

        Result<TenantConfiguration> result = tenantService.setBusinessHours(
                tenantId, DayOfWeek.MONDAY, LocalTime.of(9, 0), LocalTime.of(17, 0)
        );

        assertThat(result.isFailure()).isTrue();
    }

    @Test
    @DisplayName("setBusinessHoursClosed should mark day as closed and save")
    void setBusinessHoursClosedShouldMarkAsClosed() {
        stubSave();
        when(tenantRepository.findById(tenantId.value())).thenReturn(Optional.of(tenant));

        Result<TenantConfiguration> result = tenantService.setBusinessHoursClosed(tenantId, DayOfWeek.SUNDAY);

        assertThat(result.isSuccess()).isTrue();
        verify(tenantRepository).save(tenant);
    }

    @Test
    @DisplayName("addService should add service and save")
    void addServiceShouldAddAndSave() {
        stubSave();
        when(tenantRepository.findById(tenantId.value())).thenReturn(Optional.of(tenant));
        ServiceDefinition service = new ServiceDefinition(
                tenantId.value(), "Haircut", "30 min haircut", 30, BigDecimal.valueOf(50), true
        );

        Result<TenantConfiguration> result = tenantService.addService(tenantId, service);

        assertThat(result.isSuccess()).isTrue();
        verify(tenantRepository).save(tenant);
    }

    @Test
    @DisplayName("addService should return failure when tenant not found")
    void addServiceShouldReturnFailureWhenNotFound() {
        when(tenantRepository.findById(tenantId.value())).thenReturn(Optional.empty());
        ServiceDefinition service = new ServiceDefinition(
                tenantId.value(), "Haircut", "desc", 30, BigDecimal.valueOf(50), true
        );

        Result<TenantConfiguration> result = tenantService.addService(tenantId, service);

        assertThat(result.isFailure()).isTrue();
    }

    @Test
    @DisplayName("removeService should remove service and save")
    void removeServiceShouldRemoveAndSave() {
        stubSave();
        when(tenantRepository.findById(tenantId.value())).thenReturn(Optional.of(tenant));
        UUID serviceId = UUID.randomUUID();

        Result<TenantConfiguration> result = tenantService.removeService(tenantId, serviceId);

        assertThat(result.isSuccess()).isTrue();
        verify(tenantRepository).save(tenant);
    }

    @Test
    @DisplayName("removeService should return failure when tenant not found")
    void removeServiceShouldReturnFailureWhenNotFound() {
        when(tenantRepository.findById(tenantId.value())).thenReturn(Optional.empty());

        Result<TenantConfiguration> result = tenantService.removeService(tenantId, UUID.randomUUID());

        assertThat(result.isFailure()).isTrue();
    }

    @Test
    @DisplayName("addFaqEntry should add entry and save")
    void addFaqEntryShouldAddAndSave() {
        stubSave();
        when(tenantRepository.findById(tenantId.value())).thenReturn(Optional.of(tenant));

        Result<TenantConfiguration> result = tenantService.addFaqEntry(tenantId, "What is your price?", "50 PLN");

        assertThat(result.isSuccess()).isTrue();
        verify(tenantRepository).save(tenant);
    }

    @Test
    @DisplayName("addFaqEntry should return failure when tenant not found")
    void addFaqEntryShouldReturnFailureWhenNotFound() {
        when(tenantRepository.findById(tenantId.value())).thenReturn(Optional.empty());

        Result<TenantConfiguration> result = tenantService.addFaqEntry(tenantId, "Q", "A");

        assertThat(result.isFailure()).isTrue();
    }

    @Test
    @DisplayName("removeFaqEntry should remove entry and save")
    void removeFaqEntryShouldRemoveAndSave() {
        stubSave();
        when(tenantRepository.findById(tenantId.value())).thenReturn(Optional.of(tenant));

        Result<TenantConfiguration> result = tenantService.removeFaqEntry(tenantId, "What is your price?");

        assertThat(result.isSuccess()).isTrue();
        verify(tenantRepository).save(tenant);
    }

    @Test
    @DisplayName("removeFaqEntry should return failure when tenant not found")
    void removeFaqEntryShouldReturnFailureWhenNotFound() {
        when(tenantRepository.findById(tenantId.value())).thenReturn(Optional.empty());

        Result<TenantConfiguration> result = tenantService.removeFaqEntry(tenantId, "Q");

        assertThat(result.isFailure()).isTrue();
    }

    @Test
    @DisplayName("deleteTenant should delete when exists")
    void deleteTenantShouldDeleteWhenExists() {
        when(tenantRepository.existsById(tenantId.value())).thenReturn(true);

        Result<Void> result = tenantService.deleteTenant(tenantId);

        assertThat(result.isSuccess()).isTrue();
        verify(tenantRepository).deleteById(tenantId.value());
    }

    @Test
    @DisplayName("deleteTenant should return failure when not found")
    void deleteTenantShouldReturnFailureWhenNotFound() {
        when(tenantRepository.existsById(tenantId.value())).thenReturn(false);

        Result<Void> result = tenantService.deleteTenant(tenantId);

        assertThat(result.isFailure()).isTrue();
        verify(tenantRepository, never()).deleteById(any());
    }

    @Test
    @DisplayName("findById should return tenant when found")
    void findByIdShouldReturnTenantWhenFound() {
        when(tenantRepository.findById(tenantId.value())).thenReturn(Optional.of(tenant));

        Optional<TenantConfiguration> result = tenantService.findById(tenantId);

        assertThat(result).isPresent();
    }

    @Test
    @DisplayName("findAll should return all tenants")
    void findAllShouldReturnAllTenants() {
        when(tenantRepository.findAll(any(Pageable.class))).thenReturn(new PageImpl<>(List.of(tenant)));

        Page<TenantConfiguration> result = tenantService.findAll(PageRequest.of(0, 20));

        assertThat(result.getContent()).hasSize(1);
    }
}
