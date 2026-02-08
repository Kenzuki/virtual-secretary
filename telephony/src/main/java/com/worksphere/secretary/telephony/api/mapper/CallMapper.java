package com.worksphere.secretary.telephony.api.mapper;

import com.worksphere.secretary.conversation.domain.model.Conversation;
import com.worksphere.secretary.conversation.domain.model.Turn;
import com.worksphere.secretary.telephony.api.dto.*;
import com.worksphere.secretary.telephony.domain.model.Call;
import com.worksphere.secretary.telephony.domain.model.CallStatistics;
import com.worksphere.secretary.telephony.domain.model.MediaStreamSession;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.springframework.data.domain.Page;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * MapStruct mapper for Call entity to DTO conversion.
 */
@Mapper(componentModel = "spring")
public interface CallMapper {

    @Mapping(target = "twilioCallSid", expression = "java(call.getTwilioCallSid().value())")
    @Mapping(target = "callerId", expression = "java(call.getCallerId().phoneNumber())")
    @Mapping(target = "direction", expression = "java(call.getDirection().name())")
    @Mapping(target = "status", expression = "java(call.getStatus().name())")
    @Mapping(target = "startedAt", expression = "java(formatDateTime(call.getStartedAt()))")
    @Mapping(target = "answeredAt", expression = "java(formatDateTime(call.getAnsweredAt()))")
    @Mapping(target = "endedAt", expression = "java(formatDateTime(call.getEndedAt()))")
    @Mapping(target = "createdAt", expression = "java(formatDateTime(call.getCreatedAt()))")
    @Mapping(target = "transcript", expression = "java(null)")
    CallResponse toResponse(Call call);

    @Mapping(target = "callerId", expression = "java(call.getCallerId().phoneNumber())")
    @Mapping(target = "direction", expression = "java(call.getDirection().name())")
    @Mapping(target = "status", expression = "java(call.getStatus().name())")
    @Mapping(target = "hasRecording", expression = "java(call.hasRecording())")
    @Mapping(target = "startedAt", expression = "java(formatDateTime(call.getStartedAt()))")
    @Mapping(target = "createdAt", expression = "java(formatDateTime(call.getCreatedAt()))")
    CallListItemResponse toListItemResponse(Call call);

    default PagedCallResponse toPagedResponse(Page<Call> page) {
        return new PagedCallResponse(
            page.getContent().stream()
                .map(this::toListItemResponse)
                .toList(),
            page.getNumber(),
            page.getSize(),
            page.getTotalElements(),
            page.getTotalPages(),
            page.hasNext(),
            page.hasPrevious()
        );
    }

    default CallStatisticsResponse toStatisticsResponse(CallStatistics stats) {
        // Build callsByStatus map
        Map<String, Long> callsByStatus = new HashMap<>();
        callsByStatus.put("COMPLETED", stats.completedCalls());
        callsByStatus.put("FAILED", stats.failedCalls());
        callsByStatus.put("NO_ANSWER", stats.noAnswerCalls());
        callsByStatus.put("ACTIVE", stats.activeCalls());

        // Convert top callers
        List<TopCallerResponse> topCallers = stats.topCallersRaw().stream()
            .map(row -> new TopCallerResponse(
                (String) row[0],  // callerId
                ((Number) row[1]).longValue()  // count
            ))
            .collect(Collectors.toList());

        return new CallStatisticsResponse(
            stats.totalCalls(),
            stats.completedCalls(),
            stats.failedCalls(),
            stats.noAnswerCalls(),
            stats.activeCalls(),
            callsByStatus,
            stats.averageDuration(),
            stats.totalDuration(),
            stats.callsWithRecording(),
            topCallers
        );
    }

    default String formatDateTime(LocalDateTime dateTime) {
        return dateTime != null ? dateTime.toString() : null;
    }

    /**
     * Maps a Turn entity to ConversationTurnDto.
     *
     * @param turn the turn entity
     * @return the turn DTO
     */
    default ConversationTurnDto toTurnDto(Turn turn) {
        return new ConversationTurnDto(
            turn.getRole().name(),
            turn.getContent(),
            turn.getTimestamp().toString(),
            turn.getSequenceNumber()
        );
    }

    /**
     * Maps Conversation and MediaStreamSession to CallTranscriptDto.
     *
     * @param conversation the conversation entity (may be null)
     * @param session the media stream session (may be null)
     * @return the transcript DTO (never null, but may have empty turns)
     */
    default CallTranscriptDto toTranscriptDto(Conversation conversation, MediaStreamSession session) {
        List<ConversationTurnDto> turns = conversation != null
            ? conversation.getTurns().stream()
                .map(this::toTurnDto)
                .toList()
            : Collections.emptyList();

        String rawTranscript = session != null
            ? session.getCurrentTranscript()
            : null;

        Double confidence = session != null
            ? session.getTranscriptConfidence()
            : null;

        return new CallTranscriptDto(turns, rawTranscript, confidence);
    }

    /**
     * Maps Call entity with transcript to CallResponse.
     *
     * @param call the call entity
     * @param transcript the transcript DTO (may be null)
     * @return the call response DTO
     */
    @Mapping(target = "twilioCallSid", expression = "java(call.getTwilioCallSid().value())")
    @Mapping(target = "callerId", expression = "java(call.getCallerId().phoneNumber())")
    @Mapping(target = "direction", expression = "java(call.getDirection().name())")
    @Mapping(target = "status", expression = "java(call.getStatus().name())")
    @Mapping(target = "startedAt", expression = "java(formatDateTime(call.getStartedAt()))")
    @Mapping(target = "answeredAt", expression = "java(formatDateTime(call.getAnsweredAt()))")
    @Mapping(target = "endedAt", expression = "java(formatDateTime(call.getEndedAt()))")
    @Mapping(target = "createdAt", expression = "java(formatDateTime(call.getCreatedAt()))")
    @Mapping(target = "transcript", source = "transcript")
    CallResponse toResponseWithTranscript(Call call, CallTranscriptDto transcript);
}
