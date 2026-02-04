package com.worksphere.secretary.telephony.domain.model;

import java.util.List;

/**
 * Value object containing call statistics for a tenant.
 */
public record CallStatistics(
    long totalCalls,
    long completedCalls,
    long failedCalls,
    long noAnswerCalls,
    long activeCalls,
    long callsWithRecording,
    Double averageDuration,
    Integer totalDuration,
    List<Object[]> topCallersRaw
) {}
