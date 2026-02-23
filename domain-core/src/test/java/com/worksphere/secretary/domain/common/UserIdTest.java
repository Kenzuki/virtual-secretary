package com.worksphere.secretary.domain.common;

import com.worksphere.secretary.domain.exception.ValidationException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class UserIdTest {

    @Test
    @DisplayName("should create UserId from UUID")
    void shouldCreateFromUuid() {
        UUID uuid = UUID.randomUUID();
        UserId userId = UserId.of(uuid);

        assertThat(userId.value()).isEqualTo(uuid);
    }

    @Test
    @DisplayName("should create UserId from valid UUID string")
    void shouldCreateFromValidUuidString() {
        String uuidString = UUID.randomUUID().toString();
        UserId userId = UserId.of(uuidString);

        assertThat(userId.value().toString()).isEqualTo(uuidString);
    }

    @Test
    @DisplayName("should generate unique UserId")
    void shouldGenerateUniqueUserId() {
        UserId id1 = UserId.generate();
        UserId id2 = UserId.generate();

        assertThat(id1.value()).isNotEqualTo(id2.value());
    }

    @Test
    @DisplayName("should throw ValidationException for null UUID")
    void shouldThrowForNullUuid() {
        assertThatThrownBy(() -> UserId.of((UUID) null))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("UserId cannot be null");
    }

    @Test
    @DisplayName("should throw ValidationException for null String")
    void shouldThrowForNullString() {
        assertThatThrownBy(() -> UserId.of((String) null))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("UserId cannot be null");
    }

    @Test
    @DisplayName("should throw ValidationException for invalid UUID string")
    void shouldThrowForInvalidUuidString() {
        assertThatThrownBy(() -> UserId.of("not-a-valid-uuid"))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("Invalid UserId format");
    }

    @Test
    @DisplayName("should implement value-based equality")
    void shouldImplementValueBasedEquality() {
        UUID uuid = UUID.randomUUID();
        UserId id1 = UserId.of(uuid);
        UserId id2 = UserId.of(uuid);

        assertThat(id1).isEqualTo(id2);
        assertThat(id1.hashCode()).isEqualTo(id2.hashCode());
    }

    @Test
    @DisplayName("should convert to string representation")
    void shouldConvertToString() {
        UUID uuid = UUID.randomUUID();
        UserId userId = UserId.of(uuid);

        assertThat(userId.toString()).isEqualTo(uuid.toString());
    }
}
