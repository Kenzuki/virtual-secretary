# Stage 7.3: Media Streaming - Testing Guide

## Prerequisites

1. **Running Application**
   ```bash
   ./gradlew :api-gateway:bootRun
   ```

2. **Database Running**
   - PostgreSQL with the application database
   - Flyway will automatically apply V7 migration

3. **Ngrok for Local Testing**
   ```bash
   ngrok http 8080
   ```

4. **Twilio Account**
   - Account SID, Auth Token, and Phone Number
   - Update webhook URLs to point to ngrok URL

## Configuration

Update `application.yml` or environment variables:

```yaml
telephony:
  twilio:
    account-sid: ${TWILIO_ACCOUNT_SID}
    auth-token: ${TWILIO_AUTH_TOKEN}
    phone-number: ${TWILIO_PHONE_NUMBER}
    webhook-base-url: https://your-ngrok-url.ngrok.io
    media-streaming:
      enabled: true
      buffer-size: 1000
      audio-send-interval-ms: 20
```

## Unit Tests

Run the unit tests to verify core functionality:

```bash
# All tests
./gradlew :telephony:test

# Specific tests
./gradlew :telephony:test --tests "AudioBufferManagerTest"
./gradlew :telephony:test --tests "MediaStreamSessionTest"
```

### Expected Results
- ✅ All buffer operations work correctly
- ✅ Session state transitions are validated
- ✅ Metrics are tracked properly

## Integration Testing

### 1. Check WebSocket Endpoint

Verify the WebSocket endpoint is available:

```bash
curl -i -N \
  -H "Connection: Upgrade" \
  -H "Upgrade: websocket" \
  -H "Sec-WebSocket-Version: 13" \
  -H "Sec-WebSocket-Key: test" \
  http://localhost:8080/api/telephony/media-stream
```

**Expected Response:**
```
HTTP/1.1 101 Switching Protocols
Upgrade: websocket
Connection: Upgrade
```

### 2. Check Database Migration

Verify the migration applied successfully:

```sql
-- Connect to your database
psql -d your_database

-- Check table exists
\d media_stream_sessions

-- Should show the table structure with:
-- - id, call_id, stream_sid, twilio_call_sid
-- - status, codec, sample_rate, track
-- - timestamps and metrics
```

### 3. Check TwiML Generation

The TwiML should now include a `<Stream>` element when media streaming is enabled:

```bash
# Make a test call to your Twilio number
# Check logs for TwiML output
```

**Expected TwiML:**
```xml
<?xml version="1.0" encoding="UTF-8"?>
<Response>
  <Say language="pl-PL" voice="woman">Połączono ze wirtualnym sekretarzem.</Say>
  <Start>
    <Stream url="wss://your-ngrok-url.ngrok.io/api/telephony/media-stream" track="both_tracks"/>
  </Start>
  <Pause length="60"/>
</Response>
```

## Manual Testing with Twilio

### Setup

1. **Update Twilio Webhook URL**
   - Go to Twilio Console → Phone Numbers
   - Select your phone number
   - Update "A call comes in" webhook to: `https://your-ngrok-url.ngrok.io/api/telephony/webhooks/incoming-call`

2. **Call Your Twilio Number**
   ```
   Call from your phone to the Twilio number
   ```

### Expected Flow

1. **Call Initiated**
   - Log: `Processing incoming call: CallSid=CA..., From=+..., To=+...`
   - Log: `Creating media stream session for call ...`
   - Log: `Using media streaming for call ...`

2. **WebSocket Connection**
   - Log: `WebSocket connection established: ...`
   - Log: `Twilio Media Stream connected: protocol=..., version=...`

3. **Stream Start**
   - Log: `Stream starting for call CA...`
   - Log: `Creating media stream session for call ...`
   - Log: `Media stream session created and activated: ...`

4. **Media Chunks Received**
   - Log: `Buffered incoming audio chunk: seq=0, size=...`
   - Log: `Buffered incoming audio chunk: seq=100, size=...` (every 100th)

5. **Stream Stop**
   - Log: `Stream stopping`
   - Log: `Media stream stopped: received=..., sent=...`
   - Log: `WebSocket connection closed`

### Database Verification

After the call ends, check the database:

```sql
-- View created session
SELECT
  id,
  stream_sid,
  twilio_call_sid,
  status,
  codec,
  sample_rate,
  track,
  total_audio_chunks_received,
  total_audio_chunks_sent,
  started_at,
  ended_at
FROM media_stream_sessions
ORDER BY created_at DESC
LIMIT 1;
```

**Expected Data:**
- `status`: STOPPED (if call ended normally)
- `codec`: "PCMU" or similar
- `sample_rate`: 8000
- `track`: "both_tracks" or "inbound_track"
- `total_audio_chunks_received`: > 0 (should have received audio)
- `total_audio_chunks_sent`: 0 (no TTS yet, Stage 8)

## Troubleshooting

### WebSocket Connection Fails

**Symptom:** No WebSocket logs after call starts

**Check:**
1. Is `media-streaming.enabled` set to `true`?
2. Is the WebSocket endpoint accessible?
3. Is ngrok running and webhook URL updated in Twilio?

**Debug:**
```bash
# Check logs for errors
grep "WebSocket" logs/application.log

# Test WebSocket endpoint directly
wscat -c ws://localhost:8080/api/telephony/media-stream
```

### No Audio Chunks Received

**Symptom:** Session created but `total_audio_chunks_received` is 0

**Check:**
1. Is the `<Stream>` element present in TwiML?
2. Are there any errors in Twilio debugger?
3. Is the track set to "both_tracks" or "inbound_track"?

**Debug:**
```bash
# Check Twilio Media Stream events
# Twilio Console → Monitor → Logs → Calls → Select call → Media Streams
```

### Session Not Created

**Symptom:** Call connects but no session in database

**Check:**
1. Is the Call entity created first?
2. Are there any exceptions in logs?
3. Is DEFAULT_TENANT_ID set?

**Debug:**
```sql
-- Check if call was created
SELECT * FROM calls WHERE twilio_call_sid = 'CA...';

-- Check application logs
grep "ERROR" logs/application.log | grep -i stream
```

### Buffer Overflow

**Symptom:** Warning logs about dropped chunks

**Check:**
```bash
grep "buffer full" logs/application.log
```

**Fix:**
- Increase `buffer-size` in configuration
- Check if audio processing (STT) is working in Stage 8

## Performance Verification

### Buffer Statistics

Check buffer sizes during active call:

```bash
# Add temporary endpoint or log buffer stats
# MediaStreamService.getBufferStats(streamSid)
```

### Session Cleanup

Verify stale session cleanup (5-minute timeout):

```sql
-- Should not have ACTIVE sessions older than 5 minutes
SELECT
  stream_sid,
  status,
  started_at,
  NOW() - started_at as duration
FROM media_stream_sessions
WHERE status = 'ACTIVE'
  AND started_at < NOW() - INTERVAL '5 minutes';
```

## Next Steps

Once Stage 7.3 is verified:

1. ✅ WebSocket connection established
2. ✅ Audio chunks received and buffered
3. ✅ Sessions tracked in database
4. ✅ Proper cleanup on disconnect

**Ready for Stage 8:** STT/TTS Integration
- Connect incoming buffer to Deepgram STT
- Connect outgoing buffer to ElevenLabs TTS
- Implement conversation orchestrator
