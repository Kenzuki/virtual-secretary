package com.worksphere.secretary.telephony.api.dto;

/**
 * Response DTO for top caller statistics.
 */
public record TopCallerResponse(
    String callerId,
    long callCount
) {}
