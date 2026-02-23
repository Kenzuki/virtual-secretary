package com.worksphere.secretary.domain.common;

import com.worksphere.secretary.domain.exception.ValidationException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class TenantIdTest {

    @Test
    @DisplayName("should create TenantId from UUID")
    void shouldCreateFromUuid() {
        UUID uuid = UUID.randomUUID();
        TenantId tenantId = TenantId.of(uuid);

        assertThat(tenantId.value()).isEqualTo(uuid);
    }

    @Test
    @DisplayName("should create TenantId from valid UUID string")
    void shouldCreateFromValidUuidString() {
        String uuidString = UUID.randomUUID().toString();
        TenantId tenantId = TenantId.of(uuidString);

        assertThat(tenantId.value().toString()).isEqualTo(uuidString);
    }

    @Test
    @DisplayName("should generate unique TenantId")
    void shouldGenerateUniqueTenantId() {
        TenantId id1 = TenantId.generate();
        TenantId id2 = TenantId.generate();

        assertThat(id1.value()).isNotEqualTo(id2.value());
    }

    @Test
    @DisplayName("should throw ValidationException for null UUID")
    void shouldThrowForNullUuid() {
        assertThatThrownBy(() -> TenantId.of((UUID) null))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("TenantId cannot be null");
    }

    @Test
    @DisplayName("should throw ValidationException for null String")
    void shouldThrowForNullString() {
        assertThatThrownBy(() -> TenantId.of((String) null))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("TenantId cannot be null");
    }

    @Test
    @DisplayName("should throw ValidationException for invalid UUID string")
    void shouldThrowForInvalidUuidString() {
        assertThatThrownBy(() -> TenantId.of("not-a-uuid"))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("Invalid TenantId format");
    }

    @Test
    @DisplayName("should implement value-based equality")
    void shouldImplementValueBasedEquality() {
        UUID uuid = UUID.randomUUID();
        TenantId id1 = TenantId.of(uuid);
        TenantId id2 = TenantId.of(uuid);

        assertThat(id1).isEqualTo(id2);
        assertThat(id1.hashCode()).isEqualTo(id2.hashCode());
    }

    @Test
    @DisplayName("should convert to string representation")
    void shouldConvertToString() {
        UUID uuid = UUID.randomUUID();
        TenantId tenantId = TenantId.of(uuid);

        assertThat(tenantId.toString()).isEqualTo(uuid.toString());
    }
}
