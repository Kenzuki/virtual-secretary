# Telephony Module Security Audit
**Date:** February 8, 2026
**Module:** @telephony

## Executive Summary
A review of the telephony module identified several security concerns, including critical tenant isolation issues, missing signature validation in specific controllers, and incomplete GDPR compliance measures.

## Findings

### 1. Critical: Missing Multi-Tenant Isolation
The `TwilioWebhookService` currently relies on a hardcoded or environment-variable based Tenant ID for all incoming calls. This effectively treats all callers as belonging to a single default tenant, which is a major violation of multi-tenant architecture.

*   **Location:** `TwilioWebhookService.java`
*   **Issue:** `extractTenantIdFromNumber` method returns `DEFAULT_TENANT_ID`.
*   **Recommendation:** Implement the `tenant_phone_numbers` table lookup immediately. Ensure that if a number is not found, the call is rejected or routed to a generic system-wide handler, never a default tenant.

### 2. Missing Signature Validation in Escalation Endpoints
While `TwilioWebhookController` correctly validates signatures, the `EscalationTwiMLController` does not.

*   **Location:** `EscalationTwiMLController.java`
*   **Issue:** Endpoints like `/api/telephony/escalation/{sessionId}/completed` modify system state (completing/failing sessions) but lack `TwilioSignatureValidator` checks.
*   **Risk:** An attacker who guesses a `sessionId` (UUID) could manipulate escalation states or inject malicious TwiML triggers.
*   **Recommendation:** Apply `TwilioSignatureValidator` to all endpoints in this controller, just as it is done in `TwilioWebhookController`.

### 3. PII Leakage in Logs
Caller information is being logged in plain text.

*   **Location:** `TwilioWebhookController.java`, `TwilioWebhookService.java`
*   **Issue:** `logger.info("Incoming call webhook: CallSid={}, From={}, To={}", ...)` logs full phone numbers.
*   **Recommendation:** Implement a masking utility (e.g., `LogMasker.maskPhoneNumber(String)`) to show only the last 4 digits in logs.

### 4. Incomplete Data Deletion (GDPR)
The recording deletion logic is incomplete.

*   **Location:** `CallService.java`
*   **Issue:** `deleteRecording` only removes the URL from the local database (`// TODO: Delete actual recording from Twilio`).
*   **Risk:** User data remains on Twilio servers despite a "delete" request, violating GDPR/privacy requirements.
*   **Recommendation:** Implement the `Twilio.rest.api.v2010.account.Recording.deleter(recordingSid).delete()` call.

### 5. Unsecured WebSocket Media Stream
The media stream for voice processing lacks authentication.

*   **Location:** `MediaStreamService.java`
*   **Issue:** The WebSocket endpoint accepts connections based on `streamSid` but doesn't validate that the connection initiator is actually Twilio.
*   **Recommendation:** Pass a secure, short-lived token (JWT) in the TwiML `<Stream>` custom parameters (`<Parameter name="token" value="..." />`) and validate it upon WebSocket connection establishment.

### 6. Hardcoded Credentials Risk
While properties are used, ensure `TwilioProperties`, `DeepgramProperties`, and `ElevenLabsProperties` are populated *strictly* from environment variables or a secrets manager in production, never from a `application.yml` committed to the repository.

## Immediate Action Plan
1.  **Fix Tenant Lookup:** Priority #1 to prevent cross-tenant data leaks.
2.  **Secure Escalation Controller:** Add signature validation to `EscalationTwiMLController`.
3.  **Mask Logs:** Update logging statements to redact phone numbers.
4.  **Finish Deletion Logic:** Implement the API call to remove recordings from Twilio.
