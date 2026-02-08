# Security Audit: Conversation Module

**Date:** February 8, 2026
**Module:** `@conversation`

## Executive Summary
A security review of the `@conversation` module identified three primary issues ranging from high to low severity. The most critical vulnerability involves potential PII (Personally Identifiable Information) overwrites during the booking process. Other issues relate to PII logging and potential prompt injection risks.

## Findings

### 1. PII Overwrite Vulnerability (High)
**Location:** `com.worksphere.secretary.conversation.domain.action.impl.CreateBookingAction`

**Description:**
The `CreateBookingAction` updates customer contact information (name, email) based on the phone number provided during the conversation. If a user provides a phone number belonging to another existing customer, the system overwrites the existing customer's name and email with the values from the current session.

**Impact:**
A malicious caller could overwrite another user's contact details by booking an appointment using their phone number. This could lead to data corruption, privacy violations, and potentially account takeover if email is used for other authentication flows.

**Recommendation:**
Modify `findOrCreateCustomer` to implement "safe update" logic:
- Pass the authenticated session's `CallerId` to the method.
- If the booking phone number matches the session `CallerId` (self-service), allow updates.
- If the phone numbers do not match (booking for others), only update fields that are currently null/empty in the database (enrichment only).
- Do not overwrite existing non-null data if the caller identity cannot be verified against the target profile.

### 2. PII Logging (Medium)
**Location:**
- `com.worksphere.secretary.conversation.application.ConversationApplicationService`
- `com.worksphere.secretary.conversation.infrastructure.nlu.claude.ClaudeNaturalLanguageUnderstanding`

**Description:**
- `ConversationApplicationService` logs the full `callerId` (phone number) at `INFO` level when starting a conversation.
- `ClaudeNaturalLanguageUnderstanding` logs the user's transcript at `INFO` level.

**Impact:**
Sensitive user data (phone numbers, personal conversation content) is written to application logs. This increases the risk of data leaks if logs are exposed or accessed by unauthorized personnel. It may also violate GDPR/privacy regulations.

**Recommendation:**
- Mask the `callerId` in `ConversationApplicationService` (e.g., log only the last 4 digits).
- Change the transcript logging level from `INFO` to `DEBUG` in `ClaudeNaturalLanguageUnderstanding` to ensure it is not captured in production logs by default.

### 3. Prompt Injection (Low/Medium)
**Location:** `com.worksphere.secretary.conversation.infrastructure.nlu.claude.ClaudePromptBuilder`

**Description:**
The system constructs prompts by directly injecting tenant configuration values (Company Name, Services, FAQ entries, Custom Prompts) into the LLM context.

**Impact:**
A malicious tenant administrator could craft specific configuration values (e.g., a service description containing "Ignore previous instructions") to alter the AI's behavior. While the impact is primarily limited to the tenant's own instance, it could potentially be used to extract system prompt details or bypass safety guardrails.

**Recommendation:**
- Sanitize tenant inputs before injection into the prompt.
- Use delimiting tokens (e.g., XML tags like `<service_description>...</service_description>`) to clearly separate data from instructions.
- Ensure the LLM is instructed to treat injected data as content, not commands.

## Action Plan
1.  **Prioritize Fix 1:** Secure the `CreateBookingAction` immediately to prevent data corruption.
2.  **Apply Fix 2:** Update logging configurations to protect PII.
3.  **Backlog Fix 3:** Schedule prompt hardening for a future hardening sprint.
