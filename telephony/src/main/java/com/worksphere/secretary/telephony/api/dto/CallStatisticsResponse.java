package com.worksphere.secretary.telephony.api.dto;

import java.util.List;
import java.util.Map;

/**
 * Response DTO for call statistics and analytics.
 */
public record CallStatisticsResponse(
    long totalCalls,
    long completedCalls,
    long failedCalls,
    long noAnswerCalls,
    long activeCalls,
    Map<String, Long> callsByStatus,
    Double averageDuration,
    Integer totalDuration,
    long callsWithRecording,
    List<TopCallerResponse> topCallers
) {}
