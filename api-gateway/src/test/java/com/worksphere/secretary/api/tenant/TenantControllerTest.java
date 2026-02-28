package com.worksphere.secretary.api.tenant;

import com.worksphere.secretary.domain.common.TenantId;
import com.worksphere.secretary.domain.core.Result;
import com.worksphere.secretary.infrastructure.security.ApiKeyPrincipal;
import com.worksphere.secretary.tenant.api.dto.TenantConfigurationRequest;
import com.worksphere.secretary.tenant.api.dto.TenantConfigurationResponse;
import com.worksphere.secretary.tenant.api.dto.TenantSummaryResponse;
import com.worksphere.secretary.tenant.api.mapper.TenantMapper;
import com.worksphere.secretary.tenant.application.TenantService;
import com.worksphere.secretary.tenant.domain.TenantConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.security.core.Authentication;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Optional;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(TenantController.class)
@ActiveProfiles("test")
class TenantControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private TenantService tenantService;

    @MockitoBean
    private TenantMapper tenantMapper;

    @MockitoBean
    private Authentication authentication;

    private final UUID tenantId = UUID.randomUUID();

    @Test
    @WithMockUser
    void shouldGetTenantById() throws Exception {
        // Given
        ApiKeyPrincipal principal = new ApiKeyPrincipal("test-key", tenantId.toString(), "test-tenant");
        when(authentication.getPrincipal()).thenReturn(principal);

        TenantConfiguration tenant = mock(TenantConfiguration.class);
        TenantConfigurationResponse response = mock(TenantConfigurationResponse.class);

        when(tenantService.findById(any(TenantId.class))).thenReturn(Optional.of(tenant));
        when(tenantMapper.toResponse(tenant)).thenReturn(response);

        // When/Then
        mockMvc.perform(get("/api/tenants/" + tenantId).principal(authentication))
                .andExpect(status().isOk());
    }

    @Test
    @WithMockUser
    void shouldReturnNotFoundWhenTenantDoesNotExist() throws Exception {
        // Given — ownership must pass (principal matches path), but service returns empty
        UUID otherId = UUID.randomUUID();
        ApiKeyPrincipal principal = new ApiKeyPrincipal("test-key", otherId.toString(), "test-tenant");
        when(authentication.getPrincipal()).thenReturn(principal);
        when(tenantService.findById(any(TenantId.class))).thenReturn(Optional.empty());

        // When/Then
        mockMvc.perform(get("/api/tenants/" + otherId).principal(authentication))
                .andExpect(status().isNotFound());
    }

    @Test
    @WithMockUser
    void shouldGetCurrentTenant() throws Exception {
        // Given
        ApiKeyPrincipal principal = new ApiKeyPrincipal("test-key", tenantId.toString(), "test-tenant");
        when(authentication.getPrincipal()).thenReturn(principal);

        TenantConfiguration tenant = mock(TenantConfiguration.class);
        TenantConfigurationResponse response = mock(TenantConfigurationResponse.class);

        when(tenantService.findById(any(TenantId.class))).thenReturn(Optional.of(tenant));
        when(tenantMapper.toResponse(tenant)).thenReturn(response);

        // When/Then
        mockMvc.perform(get("/api/tenants/current")
                        .principal(authentication))
                .andExpect(status().isOk());
    }

    @Test
    @WithMockUser
    void shouldReturnUnauthorizedForCurrentTenantWhenNotAuthenticated() throws Exception {
        // Given - authentication without ApiKeyPrincipal
        when(authentication.getPrincipal()).thenReturn("anonymous");

        // When/Then
        mockMvc.perform(get("/api/tenants/current")
                        .principal(authentication))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @WithMockUser
    void shouldListAllTenants() throws Exception {
        // Given
        ApiKeyPrincipal principal = new ApiKeyPrincipal("test-key", tenantId.toString(), "test-tenant");
        when(authentication.getPrincipal()).thenReturn(principal);

        TenantConfiguration tenant = mock(TenantConfiguration.class);
        TenantSummaryResponse summary = mock(TenantSummaryResponse.class);

        when(tenantService.findById(any(TenantId.class))).thenReturn(Optional.of(tenant));
        when(tenantMapper.toSummaryResponse(tenant)).thenReturn(summary);

        // When/Then
        mockMvc.perform(get("/api/tenants").principal(authentication))
                .andExpect(status().isOk());
    }

    @Test
    @WithMockUser
    void shouldReturnUnauthorizedWhenListingTenantsWithoutPrincipal() throws Exception {
        // Given — no valid ApiKeyPrincipal
        when(authentication.getPrincipal()).thenReturn("anonymous");

        // When/Then
        mockMvc.perform(get("/api/tenants").principal(authentication))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @WithMockUser
    void shouldReturnNotFoundWhenListingTenantsAndTenantMissing() throws Exception {
        // Given — valid principal but service returns empty
        ApiKeyPrincipal principal = new ApiKeyPrincipal("test-key", tenantId.toString(), "test-tenant");
        when(authentication.getPrincipal()).thenReturn(principal);
        when(tenantService.findById(any(TenantId.class))).thenReturn(Optional.empty());

        // When/Then
        mockMvc.perform(get("/api/tenants").principal(authentication))
                .andExpect(status().isNotFound());
    }

    @Test
    @WithMockUser
    void shouldCreateTenant() throws Exception {
        // Given
        TenantConfiguration tenant = mock(TenantConfiguration.class);
        TenantConfigurationResponse response = mock(TenantConfigurationResponse.class);
        TenantId mockTenantId = TenantId.generate();

        when(tenant.getTenantId()).thenReturn(mockTenantId);
        when(tenantService.createTenant(any())).thenReturn(Result.success(tenant));
        when(tenantService.updateTenant(any(), any())).thenReturn(Result.success(tenant));
        when(tenantMapper.toEntity(any(TenantConfigurationRequest.class))).thenReturn(tenant);
        when(tenantMapper.toResponse(tenant)).thenReturn(response);

        // When/Then
        mockMvc.perform(post("/api/tenants")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"companyName\": \"Test Company\", \"plan\": \"STARTER\"}"))
                .andExpect(status().isCreated());
    }

    @Test
    @WithMockUser
    void shouldReturnBadRequestWhenCreateTenantFails() throws Exception {
        // Given
        when(tenantService.createTenant(any())).thenReturn(Result.failure("Company name already exists"));

        // When/Then
        mockMvc.perform(post("/api/tenants")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"companyName\": \"Test Company\", \"plan\": \"STARTER\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    @WithMockUser
    void shouldDeleteTenant() throws Exception {
        // Given
        ApiKeyPrincipal principal = new ApiKeyPrincipal("test-key", tenantId.toString(), "test-tenant");
        when(authentication.getPrincipal()).thenReturn(principal);
        when(tenantService.deleteTenant(any(TenantId.class))).thenReturn(Result.success(null));

        // When/Then
        mockMvc.perform(delete("/api/tenants/" + tenantId).principal(authentication))
                .andExpect(status().isNoContent());
    }

    @Test
    @WithMockUser
    void shouldReturnNotFoundWhenDeletingNonExistentTenant() throws Exception {
        // Given — ownership must pass (principal matches path), but service returns failure
        UUID otherId = UUID.randomUUID();
        ApiKeyPrincipal principal = new ApiKeyPrincipal("test-key", otherId.toString(), "test-tenant");
        when(authentication.getPrincipal()).thenReturn(principal);
        when(tenantService.deleteTenant(any(TenantId.class))).thenReturn(Result.failure("Tenant not found"));

        // When/Then
        mockMvc.perform(delete("/api/tenants/" + otherId).principal(authentication))
                .andExpect(status().isNotFound());
    }

    @Test
    @WithMockUser
    void shouldReturnUnauthorizedWhenNoPrincipalOnGetTenant() throws Exception {
        when(authentication.getPrincipal()).thenReturn("anonymous");
        mockMvc.perform(get("/api/tenants/" + tenantId).principal(authentication))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @WithMockUser
    void shouldReturnForbiddenWhenAccessingAnotherTenantById() throws Exception {
        UUID otherTenantId = UUID.randomUUID();
        ApiKeyPrincipal principal = new ApiKeyPrincipal("test-key", tenantId.toString(), "test-tenant");
        when(authentication.getPrincipal()).thenReturn(principal);
        // principal owns tenantId, but path has otherTenantId
        mockMvc.perform(get("/api/tenants/" + otherTenantId).principal(authentication))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser
    void shouldReturnForbiddenWhenUpdatingAnotherTenant() throws Exception {
        UUID otherTenantId = UUID.randomUUID();
        ApiKeyPrincipal principal = new ApiKeyPrincipal("test-key", tenantId.toString(), "test-tenant");
        when(authentication.getPrincipal()).thenReturn(principal);
        mockMvc.perform(put("/api/tenants/" + otherTenantId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"companyName\": \"Hacked\", \"plan\": \"STARTER\"}")
                        .principal(authentication))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser
    void shouldReturnForbiddenWhenDeletingAnotherTenant() throws Exception {
        UUID otherTenantId = UUID.randomUUID();
        ApiKeyPrincipal principal = new ApiKeyPrincipal("test-key", tenantId.toString(), "test-tenant");
        when(authentication.getPrincipal()).thenReturn(principal);
        mockMvc.perform(delete("/api/tenants/" + otherTenantId).principal(authentication))
                .andExpect(status().isForbidden());
    }
}
