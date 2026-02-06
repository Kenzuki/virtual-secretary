# Stage 10.1 - Phase 6: Manual Testing Checklist

**Date:** 2026-02-06
**Purpose:** End-to-end manual testing with real Twilio integration
**Prerequisites:** Running Virtual Secretary system with Twilio WebSocket configured

---

## Setup Instructions

### 1. Environment Configuration

**Required Environment Variables:**
```bash
# Twilio Configuration
TWILIO_ACCOUNT_SID=<your_twilio_account_sid>
TWILIO_AUTH_TOKEN=<your_twilio_auth_token>
TWILIO_PHONE_NUMBER=<your_twilio_phone_number>

# ElevenLabs TTS
ELEVENLABS_API_KEY=<your_elevenlabs_api_key>
ELEVENLABS_VOICE_ID=<voice_id_for_polish_voice>

# Deepgram STT
DEEPGRAM_API_KEY=<your_deepgram_api_key>

# LLM Provider (OpenAI/Anthropic)
OPENAI_API_KEY=<your_openai_api_key>
# or
ANTHROPIC_API_KEY=<your_anthropic_api_key>

# Database
DATABASE_URL=jdbc:postgresql://localhost:5432/virtual_secretary
DATABASE_USERNAME=postgres
DATABASE_PASSWORD=<your_db_password>

# Redis
REDIS_HOST=localhost
REDIS_PORT=6379
```

### 2. Start Required Services

```bash
# Start database
docker-compose up -d postgres redis

# Start application
./gradlew :api-gateway:bootRun
```

### 3. Configure Twilio Webhook

**Twilio Console → Phone Numbers → Your Number → Voice Configuration:**
- **A CALL COMES IN:** `Webhook` → `https://your-domain.com/api/twilio/voice/incoming`
- **METHOD:** `HTTP POST`
- **PRIMARY HANDLER FAILS:** Leave default

**Media Streams Webhook (automatically configured by incoming call handler):**
- URL: `wss://your-domain.com/api/twilio/media-stream`

### 4. Ngrok Setup (for local testing)

```bash
# Start ngrok tunnel
ngrok http 8080

# Copy HTTPS URL to Twilio webhook configuration
# Example: https://abc123.ngrok.io/api/twilio/voice/incoming
```

---

## Test Scenarios

### Scenario 1: Happy Path - Information Query

**Objective:** Test basic information retrieval flow

**Steps:**
1. ☐ Call the Twilio number
2. ☐ Wait for initial greeting (should hear within 3 seconds)
3. ☐ Say: "What are your opening hours?"
4. ☐ Verify response is clear and accurate
5. ☐ Say: "Thank you, goodbye"
6. ☐ Verify goodbye message and call ends

**Expected Results:**
- ✓ Initial greeting within 3 seconds
- ✓ Clear audio quality (no distortion, lag < 2s)
- ✓ Correct information provided
- ✓ Goodbye message spoken before call ends
- ✓ No errors in logs

**Verification:**
```bash
# Check logs for successful flow
grep "streamSid=MS-" logs/application.log | tail -50

# Verify no errors
grep "ERROR" logs/application.log | tail -20
```

---

### Scenario 2: Appointment Booking Flow

**Objective:** Test multi-turn conversation with slot filling

**Steps:**
1. ☐ Call the Twilio number
2. ☐ Say: "I'd like to book an appointment"
3. ☐ Follow prompts to provide:
   - ☐ Desired date/time
   - ☐ Service type (if asked)
   - ☐ Contact information (if asked)
4. ☐ Confirm the booking when asked
5. ☐ Say goodbye

**Expected Results:**
- ✓ System correctly identifies booking intent
- ✓ All required slots are collected
- ✓ Confirmation prompt before finalizing
- ✓ Success message after confirmation
- ✓ Natural conversation flow (no awkward pauses)

**Verification:**
```bash
# Check conversation state transitions
grep "state transition" logs/application.log

# Verify booking was created
curl -X GET http://localhost:8080/api/bookings/recent
```

---

### Scenario 3: Low Confidence Recovery

**Objective:** Test handling of unclear speech

**Steps:**
1. ☐ Call the Twilio number
2. ☐ Speak very quietly or mumble intentionally
3. ☐ Listen for clarification request
4. ☐ Speak clearly the second time
5. ☐ Verify conversation continues normally

**Expected Results:**
- ✓ System asks for clarification (Polish: "Przepraszam, nie dosłyszałem...")
- ✓ No escalation after single low-confidence utterance
- ✓ Conversation recovers after clear speech
- ✓ No confusion or repeated clarifications

**Verification:**
```bash
# Check for low confidence handling
grep "Low STT confidence" logs/application.log
```

---

### Scenario 4: Silence Timeout

**Objective:** Test "Are you still there?" prompts

**Steps:**
1. ☐ Call the Twilio number
2. ☐ Say: "I have a question"
3. ☐ Remain silent for 30+ seconds
4. ☐ Listen for "Czy jesteś tam?" prompt
5. ☐ Option A: Respond to continue conversation
6. ☐ Option B: Remain silent for another 15+ seconds

**Expected Results:**
- ✓ Silence prompt after ~30 seconds
- ✓ **Option A:** Conversation continues if user responds
- ✓ **Option B:** Goodbye message after 45s total silence
- ✓ Call ends gracefully after extended silence

**Verification:**
```bash
# Check silence detection
grep "silence detected" logs/application.log

# Verify scheduled task execution
grep "checkSilenceTimeouts" logs/application.log
```

---

### Scenario 5: Conversation Timeout

**Objective:** Test maximum conversation duration limit

**Steps:**
1. ☐ Call the Twilio number
2. ☐ Have a normal conversation for 5+ minutes
   - Ask multiple questions
   - Keep conversation active
3. ☐ Listen for timeout escalation offer

**Expected Results:**
- ✓ After 5 minutes, system offers to connect to human
- ✓ Escalation message is polite and clear
- ✓ Call ends or transfers based on configuration

**Verification:**
```bash
# Check conversation duration
grep "Conversation timeout reached" logs/application.log

# Verify escalation was triggered
grep "executeEscalation.*conversation_timeout" logs/application.log
```

---

### Scenario 6: Error Recovery

**Objective:** Test system resilience to transient errors

**Steps:**
1. ☐ Call the Twilio number
2. ☐ During conversation, briefly disconnect internet (simulate network issue)
3. ☐ Reconnect within 5 seconds
4. ☐ Continue conversation

**Expected Results:**
- ✓ System handles transient errors gracefully
- ✓ Error message spoken if processing fails
- ✓ Auto-escalation only after 3 consecutive errors
- ✓ No system crash or hanging

**Verification:**
```bash
# Check error tracking
grep "ErrorTracker" logs/application.log

# Verify no critical failures
grep "CRITICAL\|FATAL" logs/application.log
```

---

### Scenario 7: Rapid Consecutive Utterances

**Objective:** Test system under fast-paced interaction

**Steps:**
1. ☐ Call the Twilio number
2. ☐ Ask multiple questions rapidly (before TTS finishes)
   - "What are your hours?"
   - "Where are you located?"
   - "Do you accept walk-ins?"
3. ☐ Verify all questions are answered

**Expected Results:**
- ✓ All utterances are processed in order
- ✓ No dropped transcripts
- ✓ Responses are coherent and complete
- ✓ No audio overlap or cutting off

**Verification:**
```bash
# Check transcript processing count
grep "Processing transcript" logs/application.log | wc -l

# Verify pipeline metrics
curl -X GET http://localhost:8080/api/voice/metrics
```

---

### Scenario 8: Auto-Escalation After Repeated Errors

**Objective:** Test escalation trigger on critical failures

**Steps:**
1. ☐ Call the Twilio number
2. ☐ Intentionally cause 3 consecutive low-confidence inputs:
   - Speak with heavy background noise
   - Mumble incoherently
   - Speak in a language not configured
3. ☐ Listen for escalation offer

**Expected Results:**
- ✓ First two low-confidence: clarification requests
- ✓ Third low-confidence: escalation offer
- ✓ Clear explanation of why escalating
- ✓ Transfer initiated (or call ends based on config)

**Verification:**
```bash
# Check error accumulation
grep "consecutive errors" logs/application.log

# Verify escalation execution
grep "handleAutoEscalation\|handleCriticalDegradation" logs/application.log
```

---

### Scenario 9: Cancellation Flow

**Objective:** Test appointment cancellation

**Steps:**
1. ☐ Call the Twilio number
2. ☐ Say: "I need to cancel my appointment"
3. ☐ Provide appointment details when asked
4. ☐ Confirm cancellation

**Expected Results:**
- ✓ System identifies cancellation intent
- ✓ Retrieves correct appointment
- ✓ Asks for confirmation before cancelling
- ✓ Cancellation confirmed with feedback

**Verification:**
```bash
# Verify cancellation action
grep "EXECUTE_CANCEL" logs/application.log

# Check booking status
curl -X GET http://localhost:8080/api/bookings/{id}
```

---

### Scenario 10: Edge Case - Immediate Goodbye

**Objective:** Test very short conversation

**Steps:**
1. ☐ Call the Twilio number
2. ☐ Wait for greeting
3. ☐ Immediately say: "Sorry, wrong number. Goodbye."

**Expected Results:**
- ✓ Greeting spoken
- ✓ Goodbye response immediate
- ✓ Call ends gracefully
- ✓ No errors or warnings in logs

**Verification:**
```bash
# Verify short conversation was handled
grep "GOODBYE" logs/application.log

# Check pipeline cleanup
grep "finalizePipeline" logs/application.log
```

---

## Audio Quality Checklist

### Voice Clarity
- ☐ No robotic or distorted speech
- ☐ Natural intonation and pacing
- ☐ No audio artifacts (clicks, pops)
- ☐ Consistent volume level

### Latency
- ☐ User speech → Response < 2 seconds (average)
- ☐ Initial greeting < 3 seconds
- ☐ No awkward pauses mid-sentence

### Language Quality
- ☐ Correct Polish pronunciation
- ☐ Natural phrase construction
- ☐ Appropriate formality level
- ☐ No translation errors

---

## System Monitoring

### Metrics to Check

**Pipeline Performance:**
```bash
# Average latency per stage
curl -X GET http://localhost:8080/api/voice/metrics | jq '.averageLatency'

# Success rate
curl -X GET http://localhost:8080/api/voice/stats | jq '.successRate'

# Active streams
curl -X GET http://localhost:8080/api/voice/active-streams
```

**Error Rates:**
```bash
# Count errors by type
grep "ERROR" logs/application.log | awk '{print $NF}' | sort | uniq -c

# Escalation frequency
grep "executeEscalation" logs/application.log | wc -l
```

**Resource Usage:**
```bash
# Memory usage
ps aux | grep java | awk '{print $4 "%"}'

# Thread count
jstack <pid> | grep "java.lang.Thread.State" | wc -l

# Database connections
psql -c "SELECT count(*) FROM pg_stat_activity;"
```

---

## Known Issues & Workarounds

### Issue 1: Occasional TTS Delays
**Symptoms:** Response delay > 3 seconds
**Workaround:** ElevenLabs API latency spike, usually resolves in 30s
**Mitigation:** Twilio TTS fallback should activate automatically

### Issue 2: Background Noise Interference
**Symptoms:** Low confidence on clear speech
**Workaround:** Deepgram sensitivity to background noise
**Mitigation:** Adjust minConfidenceThreshold in properties (currently 0.6)

### Issue 3: Long Utterances Cutoff
**Symptoms:** Long sentences truncated
**Workaround:** Twilio media stream chunking
**Mitigation:** Use silence detection to wait for complete utterance

---

## Test Execution Log

**Tester Name:** ___________________
**Date:** ___________________
**Environment:** ☐ Local ☐ Staging ☐ Production

| Scenario | Status | Issues Found | Notes |
|----------|--------|--------------|-------|
| 1. Happy Path Info Query | ☐ Pass ☐ Fail | | |
| 2. Appointment Booking | ☐ Pass ☐ Fail | | |
| 3. Low Confidence Recovery | ☐ Pass ☐ Fail | | |
| 4. Silence Timeout | ☐ Pass ☐ Fail | | |
| 5. Conversation Timeout | ☐ Pass ☐ Fail | | |
| 6. Error Recovery | ☐ Pass ☐ Fail | | |
| 7. Rapid Utterances | ☐ Pass ☐ Fail | | |
| 8. Auto-Escalation | ☐ Pass ☐ Fail | | |
| 9. Cancellation Flow | ☐ Pass ☐ Fail | | |
| 10. Immediate Goodbye | ☐ Pass ☐ Fail | | |

---

## Post-Test Cleanup

```bash
# Stop services
./gradlew --stop

# Clean up test data
psql virtual_secretary -c "DELETE FROM calls WHERE created_at < NOW() - INTERVAL '1 day';"

# Archive logs
mv logs/application.log logs/application-$(date +%Y%m%d).log

# Stop ngrok
pkill ngrok
```

---

## Sign-Off

**Test Complete:** ☐ Yes ☐ No
**Overall Result:** ☐ All Pass ☐ Minor Issues ☐ Major Issues
**Ready for Production:** ☐ Yes ☐ No ☐ With Fixes

**Tester Signature:** ___________________
**Date:** ___________________

**Issues Summary:**
_____________________________________________________________
_____________________________________________________________
_____________________________________________________________

**Recommendations:**
_____________________________________________________________
_____________________________________________________________
_____________________________________________________________
