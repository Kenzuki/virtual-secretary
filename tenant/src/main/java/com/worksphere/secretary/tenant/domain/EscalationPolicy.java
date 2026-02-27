package com.worksphere.secretary.tenant.domain;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.worksphere.secretary.domain.core.ValueObject;

import java.util.regex.Pattern;

/**
 * Value Object representing escalation policy configuration.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public final class EscalationPolicy implements ValueObject {

    private static final Pattern E164 = Pattern.compile("^\\+[1-9]\\d{1,14}$");

    public enum Strategy {
        TRANSFER_TO_NUMBER,
        VOICEMAIL,
        TAKE_MESSAGE,
        IMMEDIATE_HANGUP
    }

    private final Strategy strategy;
    private final String transferNumber;
    private final String voicemailGreeting;
    private final boolean enabled;

    @JsonCreator
    public EscalationPolicy(
            @JsonProperty("strategy") Strategy strategy,
            @JsonProperty("transferNumber") String transferNumber,
            @JsonProperty("voicemailGreeting") String voicemailGreeting,
            @JsonProperty("enabled") boolean enabled) {
        this.strategy = strategy;
        this.transferNumber = transferNumber;
        this.voicemailGreeting = voicemailGreeting;
        this.enabled = enabled;
    }

    public static EscalationPolicy transferToNumber(String phoneNumber) {
        if (phoneNumber == null || phoneNumber.trim().isEmpty()) {
            throw new IllegalArgumentException("Phone number cannot be empty for transfer strategy");
        }
        if (!E164.matcher(phoneNumber.trim()).matches()) {
            throw new IllegalArgumentException(
                    "Transfer number must be in E.164 format (e.g. +14155552671)");
        }
        return new EscalationPolicy(Strategy.TRANSFER_TO_NUMBER, phoneNumber.trim(), null, true);
    }

    public static EscalationPolicy voicemail(String greeting) {
        return new EscalationPolicy(Strategy.VOICEMAIL, null, greeting, true);
    }

    public static EscalationPolicy takeMessage() {
        return new EscalationPolicy(Strategy.TAKE_MESSAGE, null, null, true);
    }

    public static EscalationPolicy disabled() {
        return new EscalationPolicy(Strategy.IMMEDIATE_HANGUP, null, null, false);
    }

    public Strategy getStrategy() {
        return strategy;
    }

    public String getTransferNumber() {
        return transferNumber;
    }

    public String getVoicemailGreeting() {
        return voicemailGreeting;
    }

    public boolean isEnabled() {
        return enabled;
    }
}
