package com.worksphere.secretary.infrastructure.logging;

import org.slf4j.MDC;

/**
 * Utility class for managing logging context (MDC).
 * Provides type-safe access to common MDC keys.
 */
public final class LoggingContext {

    private static final String TENANT_ID = "tenantId";
    private static final String USER_ID = "userId";
    private static final String REQUEST_ID = "requestId";
    private static final String CALL_ID = "callId";
    private static final String CONVERSATION_ID = "conversationId";

    private LoggingContext() {
        // Utility class
    }

    public static void setTenantId(String tenantId) {
        if (tenantId != null) {
            MDC.put(TENANT_ID, tenantId);
        }
    }

    public static void setUserId(String userId) {
        if (userId != null) {
            MDC.put(USER_ID, userId);
        }
    }

    public static void setCallId(String callId) {
        if (callId != null) {
            MDC.put(CALL_ID, callId);
        }
    }

    public static void setConversationId(String conversationId) {
        if (conversationId != null) {
            MDC.put(CONVERSATION_ID, conversationId);
        }
    }

    public static String getTenantId() {
        return MDC.get(TENANT_ID);
    }

    public static String getUserId() {
        return MDC.get(USER_ID);
    }

    public static String getRequestId() {
        return MDC.get(REQUEST_ID);
    }

    public static String getCallId() {
        return MDC.get(CALL_ID);
    }

    public static String getConversationId() {
        return MDC.get(CONVERSATION_ID);
    }

    public static void clear() {
        MDC.clear();
    }

    public static void clearTenantId() {
        MDC.remove(TENANT_ID);
    }

    public static void clearUserId() {
        MDC.remove(USER_ID);
    }
}
