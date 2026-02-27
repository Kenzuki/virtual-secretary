package com.worksphere.secretary.tenant.domain;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class EscalationPolicyTest {

    @ParameterizedTest(name = "{0} is valid E.164")
    @ValueSource(strings = {
            "+14155552671",
            "+447911123456",
            "+123456789012345",
            "+11234567890"
    })
    @DisplayName("transferToNumber should accept valid E.164 numbers")
    void shouldAcceptValidE164Numbers(String number) {
        EscalationPolicy policy = EscalationPolicy.transferToNumber(number);

        assertThat(policy.getStrategy()).isEqualTo(EscalationPolicy.Strategy.TRANSFER_TO_NUMBER);
        assertThat(policy.getTransferNumber()).isEqualTo(number.trim());
        assertThat(policy.isEnabled()).isTrue();
    }

    @Test
    @DisplayName("transferToNumber should reject null")
    void shouldRejectNull() {
        assertThatThrownBy(() -> EscalationPolicy.transferToNumber(null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("cannot be empty");
    }

    @Test
    @DisplayName("transferToNumber should reject blank string")
    void shouldRejectBlankString() {
        assertThatThrownBy(() -> EscalationPolicy.transferToNumber("   "))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("cannot be empty");
    }

    @ParameterizedTest(name = "{0} is invalid E.164")
    @ValueSource(strings = {
            "14155552671",
            "+0441234567",
            "+1415555abcd",
            "+1234567890123456",
            "not-a-number",
            "+",
            "++14155552671"
    })
    @DisplayName("transferToNumber should reject invalid formats")
    void shouldRejectInvalidFormats(String number) {
        assertThatThrownBy(() -> EscalationPolicy.transferToNumber(number))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("E.164");
    }

    @Test
    @DisplayName("voicemail factory method works without a transfer number")
    void voicemailFactoryWorks() {
        EscalationPolicy policy = EscalationPolicy.voicemail("Please leave a message");

        assertThat(policy.getStrategy()).isEqualTo(EscalationPolicy.Strategy.VOICEMAIL);
        assertThat(policy.getTransferNumber()).isNull();
        assertThat(policy.getVoicemailGreeting()).isEqualTo("Please leave a message");
        assertThat(policy.isEnabled()).isTrue();
    }

    @Test
    @DisplayName("takeMessage factory method works without a transfer number")
    void takeMessageFactoryWorks() {
        EscalationPolicy policy = EscalationPolicy.takeMessage();

        assertThat(policy.getStrategy()).isEqualTo(EscalationPolicy.Strategy.TAKE_MESSAGE);
        assertThat(policy.getTransferNumber()).isNull();
        assertThat(policy.isEnabled()).isTrue();
    }

    @Test
    @DisplayName("disabled factory method works without a transfer number")
    void disabledFactoryWorks() {
        EscalationPolicy policy = EscalationPolicy.disabled();

        assertThat(policy.getStrategy()).isEqualTo(EscalationPolicy.Strategy.IMMEDIATE_HANGUP);
        assertThat(policy.getTransferNumber()).isNull();
        assertThat(policy.isEnabled()).isFalse();
    }
}
