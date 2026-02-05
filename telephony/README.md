# Telephony Module (Stage 7.1)

## Overview

The telephony module provides Twilio integration for managing phone calls in the Virtual Secretary system. This module handles:

- Incoming call webhooks
- Call lifecycle management (initiated → in-progress → completed/failed)
- TwiML response generation
- Call recording
- Integration with conversation module

## Escalation System (NEW - Etap 9.3)

The telephony module now includes a comprehensive call escalation system for transferring calls to human agents.

### Escalation Strategies

Four escalation strategies are supported:

1. **TRANSFER_TO_NUMBER** - Transfers call to configured phone number with fallback to voicemail
2. **VOICEMAIL** - Records voicemail message (max 120 seconds) with custom greeting
3. **TAKE_MESSAGE** - Records a message for callback
4. **IMMEDIATE_HANGUP** - Immediate call termination (when escalation disabled)

### Escalation Flow

```
User says "I want to speak to an agent"
    ↓
VoiceProcessingOrchestrator detects ConversationAction.ESCALATE
    ↓
Plays farewell message via TTS
    ↓
CallEscalationService.executeEscalation()
    ↓
Strategy selected based on tenant's EscalationPolicy
    ↓
TwilioCallManager redirects call to TwiML endpoint
    ↓
EscalationTwiMLController generates appropriate TwiML
    ↓
Webhook callbacks update EscalationSession status
```

### Escalation Components

- **CallEscalationService** - Orchestrates escalation execution
- **EscalationStrategy** - Interface for escalation strategies
- **TwilioCallManager** - Manages Twilio API calls (redirect, hangup) with retry logic
- **EscalationSession** - Tracks escalation for audit trail
- **EscalationTwiMLController** - REST endpoints for TwiML generation

### Escalation Configuration

Set escalation policy per tenant:

```java
// Transfer to phone number
EscalationPolicy policy = EscalationPolicy.transferToNumber("+15559876543");

// Or voicemail
EscalationPolicy policy = EscalationPolicy.voicemail("Please leave a message.");

tenant.setEscalationPolicy(policy);
```

### Escalation Database Schema

```sql
CREATE TABLE escalation_sessions (
    id UUID PRIMARY KEY,
    call_id UUID NOT NULL,
    tenant_id UUID NOT NULL,
    strategy VARCHAR(50) NOT NULL,
    status VARCHAR(30) NOT NULL,  -- INITIATED, IN_PROGRESS, COMPLETED, FAILED
    target_number VARCHAR(20),
    recording_url VARCHAR(500),
    created_at TIMESTAMP NOT NULL,
    completed_at TIMESTAMP,
    failure_reason TEXT
);
```

## Architecture

### Domain Model

- **Call** - Aggregate root representing a phone call
- **CallStatus** - Enum (INITIATED, IN_PROGRESS, COMPLETED, FAILED, NO_ANSWER)
- **CallDirection** - Enum (INBOUND, OUTBOUND)
- **TwilioCallSid** - Value object for Twilio Call SID
- **CallDuration** - Value object for call duration

### Domain Events

- `CallInitiated` - Published when a call starts
- `CallAnswered` - Published when a call is answered
- `CallEnded` - Published when a call completes
- `CallFailed` - Published when a call fails

### Application Services

- **CallService** - Manages call entities and persistence
- **TwilioWebhookService** - Processes Twilio webhooks
- **TwiMLGenerator** - Generates TwiML responses

### Infrastructure

- **TwilioSignatureValidator** - Validates webhook authenticity
- **TwilioClientConfiguration** - Initializes Twilio SDK

## Configuration

### Environment Variables

```bash
# Required
TWILIO_ACCOUNT_SID=ACxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxx
TWILIO_AUTH_TOKEN=your_auth_token_here
TWILIO_PHONE_NUMBER=+48123456789
TWILIO_WEBHOOK_BASE_URL=https://your-domain.com

# Optional
TWILIO_ENABLE_SIGNATURE_VALIDATION=true
TWILIO_RECORDING_ENABLED=true
TWILIO_RECORDING_MAX_DURATION=3600
DEFAULT_TENANT_ID=00000000-0000-0000-0000-000000000000
```

### Webhook URLs

Configure these URLs in the Twilio Console for your phone number:

1. **Voice Webhook** (Incoming Call):
   ```
   https://your-domain.com/api/telephony/webhooks/incoming-call
   ```
   Method: `HTTP POST`

2. **Status Callback**:
   ```
   https://your-domain.com/api/telephony/webhooks/status
   ```
   Method: `HTTP POST`

3. **Recording Status Callback**:
   ```
   https://your-domain.com/api/telephony/webhooks/recording-status
   ```
   Method: `HTTP POST`

## Testing

### Local Development with ngrok

1. Start ngrok:
   ```bash
   ngrok http 8080
   ```

2. Copy the ngrok URL (e.g., `https://abc123.ngrok.io`)

3. Set environment variable:
   ```bash
   export TWILIO_WEBHOOK_BASE_URL=https://abc123.ngrok.io
   ```

4. Update Twilio Console webhooks to use ngrok URLs

5. Call your Twilio phone number

### Using Twilio CLI

```bash
# Install Twilio CLI
brew tap twilio/brew && brew install twilio

# Login
twilio login

# Update phone number webhook
twilio phone-numbers:update +48123456789 \
  --voice-url="https://your-ngrok-url/api/telephony/webhooks/incoming-call"

# Simulate webhook (testing)
curl -X POST http://localhost:8080/api/telephony/webhooks/incoming-call \
  -d "CallSid=CA1234567890123456789012345678901234" \
  -d "From=+48987654321" \
  -d "To=+48123456789" \
  -d "CallStatus=ringing"
```

### Verify Webhooks

```bash
# Health check
curl http://localhost:8080/api/telephony/webhooks/health
```

## Database Schema

The module creates a `calls` table with the following structure:

```sql
CREATE TABLE calls (
    id UUID PRIMARY KEY,
    tenant_id UUID NOT NULL,
    twilio_call_sid VARCHAR(34) UNIQUE NOT NULL,
    caller_id VARCHAR(20) NOT NULL,
    recipient_number VARCHAR(20),
    direction VARCHAR(10) NOT NULL,
    status VARCHAR(20) NOT NULL,
    conversation_id UUID,
    recording_url VARCHAR(500),
    recording_duration INTEGER,
    duration INTEGER,
    started_at TIMESTAMP NOT NULL,
    answered_at TIMESTAMP,
    ended_at TIMESTAMP,
    created_at TIMESTAMP NOT NULL,
    updated_at TIMESTAMP NOT NULL
);
```

## Integration with Conversation Module

When an incoming call arrives:

1. `TwilioWebhookService` receives the webhook
2. Creates a `Call` entity
3. Calls `ConversationApplicationService.startConversation()`
4. Links the `Call` to the `Conversation` via `conversation_id`
5. Returns TwiML to Twilio

## Security

### Signature Validation

The module validates Twilio signatures using the `X-Twilio-Signature` header to prevent spoofed requests.

To disable validation (local development only):
```yaml
telephony:
  twilio:
    enable-signature-validation: false
```

**WARNING:** Never disable signature validation in production!

### Multi-tenancy

The module implements multi-tenancy through:
- `tenant_id` column in `calls` table
- Tenant lookup by phone number (TODO in Phase 2)
- Row-level isolation in queries

## Future Enhancements

### Stage 7.2-7.3 (Not in MVP)
- Outbound calling
- Call transfer
- Conference calling
- IVR (Interactive Voice Response)

### Stage 8 (Next Phase)
- WebSocket media streaming
- Real-time STT/TTS integration
- Voice processing pipeline

### Phase 2
- Per-tenant Twilio configuration
- Multiple phone numbers per tenant
- Advanced call routing
- Call analytics

## Troubleshooting

### Common Issues

1. **"Tenant lookup not implemented" error**
   - Set `DEFAULT_TENANT_ID` environment variable
   - OR implement proper tenant lookup in `TwilioWebhookService.extractTenantIdFromNumber()`

2. **Signature validation failures**
   - Ensure webhook URL matches exactly (including https/http)
   - Check that `TWILIO_AUTH_TOKEN` is correct
   - Verify ngrok URL hasn't changed

3. **Recording not attached**
   - Check recording webhook is configured in Twilio Console
   - Verify `TWILIO_RECORDING_ENABLED=true`
   - Check logs for recording callback errors

4. **Call status not updating**
   - Verify status callback webhook is configured
   - Check async processing is enabled (`@EnableAsync`)
   - Look for database transaction errors in logs

## API Endpoints

### Webhooks (Called by Twilio)

- `POST /api/telephony/webhooks/incoming-call` - Handle incoming calls
- `POST /api/telephony/webhooks/status` - Receive call status updates
- `POST /api/telephony/webhooks/recording-status` - Receive recording status
- `GET /api/telephony/webhooks/health` - Health check

### Admin Endpoints (Future)

These will be added in Phase 2:
- `GET /api/telephony/calls` - List calls for tenant
- `GET /api/telephony/calls/{id}` - Get call details
- `GET /api/telephony/calls/{id}/recording` - Download recording

## Monitoring

Key metrics to monitor:

- Call volume (calls per hour/day)
- Call success rate (completed vs failed)
- Average call duration
- Recording attachment rate
- Webhook processing time

## Dependencies

- Spring Boot 3.x
- Twilio SDK 10.1.5
- Spring Data JPA
- PostgreSQL

## License

Copyright © 2025 WorkSphere
