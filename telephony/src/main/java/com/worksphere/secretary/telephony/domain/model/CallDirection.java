package com.worksphere.secretary.telephony.domain.model;

/**
 * Enum representing the direction of a phone call.
 */
public enum CallDirection {
    /**
     * Incoming call (customer calling the virtual secretary).
     */
    INBOUND,

    /**
     * Outgoing call (virtual secretary calling customer).
     * Not implemented in Stage 7.1 - will be added in Phase 3.
     */
    OUTBOUND
}
