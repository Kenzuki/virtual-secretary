package com.worksphere.secretary.api.telephony;

import com.worksphere.secretary.domain.core.Result;
import com.worksphere.secretary.infrastructure.security.ApiKeyPrincipal;
import com.worksphere.secretary.telephony.api.dto.*;
import com.worksphere.secretary.telephony.api.mapper.CallMapper;
import com.worksphere.secretary.telephony.application.CallService;
import com.worksphere.secretary.telephony.domain.model.Call;
import com.worksphere.secretary.telephony.domain.model.CallStatistics;
import com.worksphere.secretary.telephony.domain.model.CallStatus;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

/**
 * REST controller for call management (Admin Panel API).
 */
@RestController
@RequestMapping("/api/telephony/calls")
public class CallController {

    private static final Logger log = LoggerFactory.getLogger(CallController.class);

    private final CallService callService;
    private final CallMapper callMapper;

    public CallController(CallService callService, CallMapper callMapper) {
        this.callService = callService;
        this.callMapper = callMapper;
    }

    /**
     * List calls with pagination and filtering.
     * <p>
     * GET /api/telephony/calls?page=0&size=20&status=COMPLETED&hasRecording=true
     */
    @GetMapping
    public ResponseEntity<PagedCallResponse> listCalls(
            Authentication authentication,
            CallFilterRequest filterRequest
    ) {
        UUID tenantId = extractTenantId(authentication);
        if (tenantId == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }

        log.debug("Listing calls for tenant {} (page={}, size={})",
                tenantId, filterRequest.page(), filterRequest.size());

        // Parse filters
        Optional<CallStatus> statusFilter = Optional.empty();
        if (filterRequest.status() != null) {
            try {
                statusFilter = Optional.of(CallStatus.valueOf(filterRequest.status().toUpperCase()));
            } catch (IllegalArgumentException e) {
                log.warn("Invalid status filter: {}", filterRequest.status());
                return ResponseEntity.badRequest().build();
            }
        }

        Optional<LocalDateTime> startDateFilter = Optional.empty();
        Optional<LocalDateTime> endDateFilter = Optional.empty();
        if (filterRequest.startDate() != null) {
            try {
                startDateFilter = Optional.of(LocalDateTime.parse(filterRequest.startDate()));
            } catch (Exception e) {
                log.warn("Invalid start date format: {}", filterRequest.startDate());
                return ResponseEntity.badRequest().build();
            }
        }
        if (filterRequest.endDate() != null) {
            try {
                endDateFilter = Optional.of(LocalDateTime.parse(filterRequest.endDate()));
            } catch (Exception e) {
                log.warn("Invalid end date format: {}", filterRequest.endDate());
                return ResponseEntity.badRequest().build();
            }
        }

        Pageable pageable = PageRequest.of(filterRequest.page(), filterRequest.size());

        Page<Call> calls = callService.getCallsPaginated(
                tenantId,
                statusFilter,
                Optional.ofNullable(filterRequest.callerId()),
                startDateFilter,
                endDateFilter,
                Optional.ofNullable(filterRequest.hasRecording()),
                pageable
        );

        PagedCallResponse response = callMapper.toPagedResponse(calls);
        return ResponseEntity.ok(response);
    }

    /**
     * Get single call by ID with transcript data.
     * <p>
     * GET /api/telephony/calls/{id}
     */
    @GetMapping("/{id}")
    public ResponseEntity<CallResponse> getCall(
            Authentication authentication,
            @PathVariable String id
    ) {
        UUID tenantId = extractTenantId(authentication);
        if (tenantId == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }

        log.debug("Getting call {} for tenant {}", id, tenantId);

        UUID callId;
        try {
            callId = UUID.fromString(id);
        } catch (IllegalArgumentException e) {
            log.warn("Invalid call ID format: {}", id);
            return ResponseEntity.badRequest().build();
        }

        return callService.getCallWithTranscript(callId, tenantId)
                .map(callWithTranscript -> {
                    CallTranscriptDto transcript = null;
                    if (callWithTranscript.conversation() != null || callWithTranscript.session() != null) {
                        transcript = callMapper.toTranscriptDto(
                            callWithTranscript.conversation(),
                            callWithTranscript.session()
                        );
                    }
                    return callMapper.toResponseWithTranscript(callWithTranscript.call(), transcript);
                })
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    /**
     * Get recording URL for a call.
     * <p>
     * GET /api/telephony/calls/{id}/recording
     */
    @GetMapping("/{id}/recording")
    public ResponseEntity<RecordingUrlResponse> getRecordingUrl(
            Authentication authentication,
            @PathVariable String id
    ) {
        UUID tenantId = extractTenantId(authentication);
        if (tenantId == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }

        log.debug("Getting recording URL for call {} (tenant {})", id, tenantId);

        UUID callId;
        try {
            callId = UUID.fromString(id);
        } catch (IllegalArgumentException e) {
            log.warn("Invalid call ID format: {}", id);
            return ResponseEntity.badRequest().build();
        }

        Result<String> result = callService.getRecordingUrl(callId, tenantId);

        if (result.isFailure()) {
            log.warn("Failed to get recording URL: {}", result.getError().orElse("Unknown"));
            return ResponseEntity.notFound().build();
        }

        String url = result.getValue().orElseThrow();
        return ResponseEntity.ok(new RecordingUrlResponse(url));
    }

    /**
     * Download the MP3 audio for a call recording.
     * <p>
     * Authentication is provided by the signed JWT {@code token} query parameter —
     * no Bearer header is required, enabling direct {@code <audio src="...">} embedding.
     * The token is obtained from {@code GET /{id}/recording} and is valid for 1 hour.
     * <p>
     * GET /api/telephony/calls/{id}/recording/download?token={jwt}
     */
    @GetMapping("/{id}/recording/download")
    public ResponseEntity<byte[]> downloadRecording(
            @PathVariable String id,
            @RequestParam String token
    ) {
        UUID callId;
        try {
            callId = UUID.fromString(id);
        } catch (IllegalArgumentException e) {
            log.warn("Invalid call ID format in download request: {}", id);
            return ResponseEntity.badRequest().build();
        }

        log.debug("Recording download requested for call {}", callId);

        Result<byte[]> result = callService.streamRecording(callId, token);

        if (result.isFailure()) {
            String error = result.getError().orElse("");
            if (error.toLowerCase().contains("token")) {
                return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
            }
            return ResponseEntity.notFound().build();
        }

        byte[] audio = result.getValue().orElseThrow();
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_TYPE, "audio/mpeg")
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"recording.mp3\"")
                .header(HttpHeaders.CONTENT_LENGTH, String.valueOf(audio.length))
                .header(HttpHeaders.CACHE_CONTROL, "no-store, no-cache, must-revalidate")
                .body(audio);
    }

    /**
     * Delete call recording (GDPR compliance).
     * <p>
     * DELETE /api/telephony/calls/{id}/recording
     */
    @DeleteMapping("/{id}/recording")
    public ResponseEntity<Void> deleteRecording(
            Authentication authentication,
            @PathVariable String id
    ) {
        UUID tenantId = extractTenantId(authentication);
        if (tenantId == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }

        log.info("Deleting recording for call {} (tenant {})", id, tenantId);

        UUID callId;
        try {
            callId = UUID.fromString(id);
        } catch (IllegalArgumentException e) {
            log.warn("Invalid call ID format: {}", id);
            return ResponseEntity.badRequest().build();
        }

        Result<Void> result = callService.deleteRecording(callId, tenantId);

        if (result.isFailure()) {
            log.error("Failed to delete recording: {}", result.getError().orElse("Unknown"));
            return ResponseEntity.notFound().build();
        }

        return ResponseEntity.noContent().build();
    }

    /**
     * Get call statistics for tenant.
     * <p>
     * GET /api/telephony/calls/statistics
     */
    @GetMapping("/statistics")
    public ResponseEntity<CallStatisticsResponse> getStatistics(
            Authentication authentication
    ) {
        UUID tenantId = extractTenantId(authentication);
        if (tenantId == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }

        log.debug("Getting call statistics for tenant {}", tenantId);

        CallStatistics stats = callService.getStatistics(tenantId);
        CallStatisticsResponse response = callMapper.toStatisticsResponse(stats);

        return ResponseEntity.ok(response);
    }

    private UUID extractTenantId(Authentication authentication) {
        if (authentication == null || !(authentication.getPrincipal() instanceof ApiKeyPrincipal principal)) {
            return null;
        }
        return UUID.fromString(principal.tenantId());
    }
}
