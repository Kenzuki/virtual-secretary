# Telephony Module - Quick Start Guide

## Prerequisites

1. PostgreSQL database running
2. Redis running (for conversation caching)
3. Twilio account with a phone number
4. ngrok (for local development)

## Setup Steps

### 1. Configure Twilio Account

1. Sign up at https://www.twilio.com/
2. Get a phone number (Phone Numbers → Buy a number)
3. Note your Account SID and Auth Token from the Console

### 2. Set Environment Variables

Create or update `.env` file:

```bash
# Copy from .env.example
cp .env.example .env

# Edit with your values
TWILIO_ACCOUNT_SID=ACxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxx
TWILIO_AUTH_TOKEN=your_auth_token_here
TWILIO_PHONE_NUMBER=+48123456789
TWILIO_WEBHOOK_BASE_URL=https://abc123.ngrok.io

# For development - use a test tenant ID
DEFAULT_TENANT_ID=550e8400-e29b-41d4-a716-446655440000
```

### 3. Run Database Migrations

The application will automatically run migrations on startup via Flyway.
Migration V15 creates the `calls` table.

To manually verify:

```bash
# Start PostgreSQL
docker compose up -d postgres

# Check migration status
./gradlew :api-gateway:flywayInfo
```

### 4. Start ngrok

```bash
# Start ngrok on port 8080
ngrok http 8080

# Note the HTTPS URL (e.g., https://abc123.ngrok.io)
# Update TWILIO_WEBHOOK_BASE_URL with this URL
```

### 5. Configure Twilio Webhooks

Go to Twilio Console → Phone Numbers → Manage → Active Numbers → Your Number

**Voice Configuration:**
- A CALL COMES IN: Webhook
- URL: `https://abc123.ngrok.io/api/telephony/webhooks/incoming-call`
- HTTP: `POST`

**Status Callback:**
- URL: `https://abc123.ngrok.io/api/telephony/webhooks/status`
- HTTP: `POST`

**Recording:**
- URL: `https://abc123.ngrok.io/api/telephony/webhooks/recording-status`
- HTTP: `POST`

### 6. Start the Application

```bash
# Build all modules
./gradlew build -x test

# Run the application
./gradlew :api-gateway:bootRun

# Or with custom port
./gradlew :api-gateway:bootRun --args='--server.port=8080'
```

### 7. Verify Setup

Check the logs for initialization:

```
INFO  Initializing Twilio SDK with account SID: AC12****1234
INFO  Twilio SDK initialized successfully
INFO  Configure these webhook URLs in Twilio Console:
INFO    - Incoming call: https://abc123.ngrok.io/api/telephony/webhooks/incoming-call
INFO    - Status callback: https://abc123.ngrok.io/api/telephony/webhooks/status
INFO    - Recording status: https://abc123.ngrok.io/api/telephony/webhooks/recording-status
```

Health check:

```bash
curl http://localhost:8080/api/telephony/webhooks/health
# Expected: {"status":"healthy","service":"twilio-webhooks","signatureValidation":"true"}
```

### 8. Make a Test Call

Call your Twilio phone number. You should:

1. Hear the greeting: "Witamy w wirtualnym biurze. Proszę czekać, łączymy."
2. See logs in the application:
   ```
   INFO  Incoming call webhook: CallSid=CA..., From=+48..., To=+48...
   INFO  Starting new conversation for tenant ... from caller +48...
   INFO  Created incoming call CA... with ID ...
   ```
3. See a new record in the database:
   ```sql
   SELECT * FROM calls ORDER BY created_at DESC LIMIT 1;
   ```

## Troubleshooting

### "Tenant lookup not implemented" Error

**Problem:** Application throws exception when receiving incoming call.

**Solution:** Set `DEFAULT_TENANT_ID` environment variable:

```bash
# Get a tenant ID from your database
psql -d virtual_secretary -c "SELECT id FROM tenants LIMIT 1;"

# Set in environment
export DEFAULT_TENANT_ID="your-tenant-id-here"
```

### Signature Validation Failures

**Problem:** Webhook returns 403 Forbidden.

**Solution 1 - Fix URL:**
- Ensure webhook URL in Twilio matches EXACTLY (including https://)
- ngrok URLs change on restart - update Twilio Console

**Solution 2 - Disable validation (dev only):**
```bash
export TWILIO_ENABLE_SIGNATURE_VALIDATION=false
```

### Webhook Timeout

**Problem:** Twilio shows "11200: HTTP retrieval failure" error.

**Solution:**
- Check ngrok is running and URL is correct
- Verify application is running on correct port
- Check firewall/security group settings

### Call Not Creating Conversation

**Problem:** Call is created but no conversation link.

**Solution:**
- Check conversation module is properly initialized
- Verify Redis is running (conversation uses Redis cache)
- Check application logs for conversation creation errors

### Recording Not Attached

**Problem:** Call completes but no recording_url.

**Solution:**
- Verify recording callback webhook is configured in Twilio
- Check `TWILIO_RECORDING_ENABLED=true`
- Look for "Recording status:" log entries
- Recording may take a few seconds to process

## Monitoring

### Key Log Messages

```bash
# Follow logs
tail -f logs/application.log

# Filter for telephony
tail -f logs/application.log | grep -i "telephony\|twilio\|call"

# Watch for incoming calls
tail -f logs/application.log | grep "Incoming call webhook"
```

### Database Queries

```sql
-- Active calls
SELECT id, twilio_call_sid, caller_id, status, started_at
FROM calls
WHERE status IN ('INITIATED', 'IN_PROGRESS')
ORDER BY started_at DESC;

-- Recent completed calls
SELECT id, twilio_call_sid, caller_id, status, duration, created_at
FROM calls
WHERE status = 'COMPLETED'
ORDER BY created_at DESC
LIMIT 10;

-- Calls with recordings
SELECT id, twilio_call_sid, caller_id, recording_url, recording_duration
FROM calls
WHERE recording_url IS NOT NULL
ORDER BY created_at DESC;

-- Call statistics
SELECT
    status,
    COUNT(*) as count,
    AVG(duration) as avg_duration_seconds
FROM calls
GROUP BY status;
```

## Next Steps

1. **Add Tests**
   - Unit tests for domain logic
   - Integration tests for webhooks
   - End-to-end tests with Twilio test numbers

2. **Implement Tenant Lookup**
   - Create `tenant_phone_numbers` table
   - Implement lookup in `TwilioWebhookService`

3. **Add Monitoring**
   - Prometheus metrics for call volume
   - Alerts for webhook failures
   - Grafana dashboard for call statistics

4. **Production Deployment**
   - Set up proper webhook URLs (not ngrok)
   - Enable signature validation
   - Configure rate limiting
   - Set up database backups

5. **Stage 8 Integration**
   - Implement media streaming
   - Connect STT/TTS services
   - Add real-time voice processing

## Useful Commands

```bash
# Check Twilio configuration
curl -X GET https://api.twilio.com/2010-04-01/Accounts/$TWILIO_ACCOUNT_SID/IncomingPhoneNumbers.json \
  -u $TWILIO_ACCOUNT_SID:$TWILIO_AUTH_TOKEN

# Simulate incoming call webhook (testing)
curl -X POST http://localhost:8080/api/telephony/webhooks/incoming-call \
  -d "CallSid=CA1234567890123456789012345678901234" \
  -d "From=+48987654321" \
  -d "To=+48123456789" \
  -d "CallStatus=ringing"

# Check database
psql -d virtual_secretary -c "SELECT COUNT(*) FROM calls;"
psql -d virtual_secretary -c "SELECT * FROM calls ORDER BY created_at DESC LIMIT 5;"

# Verify Flyway migrations
./gradlew :api-gateway:flywayInfo

# Clean build
./gradlew clean build -x test
```

## Support

For issues or questions:
1. Check logs: `logs/application.log`
2. Review Twilio Console webhook logs
3. Verify database records
4. Check Redis connection
5. Review environment variables

## References

- [Twilio Voice Documentation](https://www.twilio.com/docs/voice)
- [TwiML Reference](https://www.twilio.com/docs/voice/twiml)
- [Twilio Security](https://www.twilio.com/docs/usage/security)
- [ngrok Documentation](https://ngrok.com/docs)
