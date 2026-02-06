# Etap 11.3: SMS Notifications Testing Checklist

## Overview

This document provides a comprehensive testing guide for SMS notifications in the Virtual Secretary system. Follow these steps to verify that appointment events trigger SMS messages correctly.

## Prerequisites

Before starting tests, ensure the following components are running:

### Required Services

- [ ] **PostgreSQL** database running (port 5432)
- [ ] **Redis** running (port 6379)
- [ ] **Virtual Secretary API** running (port 8080)
- [ ] **n8n** running (port 5678)
- [ ] **Twilio account** with SMS capabilities

### Configuration Verification

Check that these configuration values are set correctly:

```bash
# In .env or environment variables
SMS_NOTIFICATIONS_ENABLED=true
TWILIO_ACCOUNT_SID=ACxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxx
TWILIO_AUTH_TOKEN=your_auth_token_here
TWILIO_SMS_FROM_NUMBER=+48123456789
WEBHOOK_BASE_URL=http://localhost:5678/webhook
```

### n8n Workflow Setup

- [ ] n8n workflow created and activated (see `etap-11.3-n8n-workflow-spec.md`)
- [ ] Webhook trigger configured at `POST /webhook/:tenantId`
- [ ] Twilio credentials configured in n8n
- [ ] All three event routes tested (Created, Rescheduled, Cancelled)

### Test Data Setup

Create test tenant and customer in database:

```sql
-- Insert test tenant
INSERT INTO tenants (id, name, phone_number, email, created_at, updated_at)
VALUES (
  '550e8400-e29b-41d4-a716-446655440000',
  'Test Kancelaria',
  '+48123456789',
  'test@kancelaria.pl',
  NOW(),
  NOW()
);

-- Insert test customer
INSERT INTO customers (id, tenant_id, name, phone_number, email, created_at)
VALUES (
  '660e8400-e29b-41d4-a716-446655440001',
  '550e8400-e29b-41d4-a716-446655440000',
  'Jan Testowy',
  '+48987654321',  -- Replace with your test phone number
  'jan.testowy@example.com',
  NOW()
);
```

**IMPORTANT:** Replace `+48987654321` with a real phone number you have access to for receiving test SMS.

---

## Test Scenario 1: Appointment Created → SMS Sent

### Objective
Verify that creating a new appointment triggers an SMS confirmation to the customer.

### Steps

#### 1. Create Appointment via API

```bash
curl -X POST http://localhost:8080/api/v1/appointments \
  -H "Content-Type: application/json" \
  -H "X-Tenant-ID: 550e8400-e29b-41d4-a716-446655440000" \
  -d '{
    "tenantId": "550e8400-e29b-41d4-a716-446655440000",
    "customerId": "660e8400-e29b-41d4-a716-446655440001",
    "customerName": "Jan Testowy",
    "customerPhone": "+48987654321",
    "customerEmail": "jan.testowy@example.com",
    "serviceType": {
      "name": "Konsultacja prawna",
      "durationMinutes": 60
    },
    "timeSlot": {
      "start": "2026-02-15T14:00:00",
      "durationMinutes": 60
    },
    "sourceCallId": "test-call-001"
  }'
```

**Expected Response:** `201 Created` with appointment JSON

#### 2. Verify Event in Outbox

```sql
-- Check that AppointmentCreated event is in outbox
SELECT id, event_type, status, retry_count, created_at, scheduled_at
FROM outbox_messages
WHERE event_type = 'AppointmentCreated'
ORDER BY created_at DESC
LIMIT 1;
```

**Expected Result:**
- `status = 'PENDING'`
- `retry_count = 0`
- `scheduled_at ≤ NOW()`

#### 3. Wait for OutboxProcessor (10 seconds max)

The `OutboxProcessor` runs every 10 seconds. Wait for next execution.

#### 4. Verify Outbox Status Changed

```sql
-- Check that status changed to PROCESSED
SELECT id, event_type, status, retry_count, processed_at
FROM outbox_messages
WHERE event_type = 'AppointmentCreated'
ORDER BY created_at DESC
LIMIT 1;
```

**Expected Result:**
- `status = 'PROCESSED'`
- `processed_at IS NOT NULL`

#### 5. Check n8n Execution Log

1. Open n8n UI: http://localhost:5678
2. Navigate to **Executions** tab
3. Find most recent execution
4. Verify:
   - ✅ Webhook received event
   - ✅ Event parsed successfully
   - ✅ Switch routed to "AppointmentCreated"
   - ✅ SMS message formatted
   - ✅ Twilio API call successful

#### 6. Verify SMS Received

**Expected SMS content:**
```
Witamy! Twoja wizyta została zarezerwowana:
📅 Data: 15.02.2026 o 14:00
🏢 Usługa: Konsultacja prawna
⏱️ Czas trwania: 60 min
📞 Kontakt: +48123456789

Do zobaczenia!
```

### Success Criteria

- [x] API returned 201 Created
- [x] Event appeared in `outbox_messages` with `status = PENDING`
- [x] After 10 seconds, status changed to `PROCESSED`
- [x] n8n execution log shows successful SMS send
- [x] Test phone number received SMS with correct content

---

## Test Scenario 2: Appointment Rescheduled → SMS Sent

### Objective
Verify that rescheduling an appointment triggers an SMS notification with old and new times.

### Steps

#### 1. Get Existing Appointment ID

Use the appointment created in Scenario 1, or query:

```sql
SELECT id FROM appointments
WHERE customer_id = '660e8400-e29b-41d4-a716-446655440001'
AND status = 'SCHEDULED'
ORDER BY created_at DESC
LIMIT 1;
```

#### 2. Reschedule Appointment via API

```bash
curl -X PUT http://localhost:8080/api/v1/appointments/{appointmentId}/reschedule \
  -H "Content-Type: application/json" \
  -H "X-Tenant-ID: 550e8400-e29b-41d4-a716-446655440000" \
  -d '{
    "timeSlot": {
      "start": "2026-02-17T10:00:00",
      "durationMinutes": 60
    }
  }'
```

Replace `{appointmentId}` with actual UUID from step 1.

**Expected Response:** `200 OK` with updated appointment JSON

#### 3. Verify Event in Outbox

```sql
SELECT id, event_type, status, retry_count, created_at
FROM outbox_messages
WHERE event_type = 'AppointmentRescheduled'
ORDER BY created_at DESC
LIMIT 1;
```

**Expected Result:** `status = 'PENDING'`

#### 4. Wait for Processing (10 seconds)

#### 5. Verify Status Changed

```sql
SELECT id, event_type, status, processed_at
FROM outbox_messages
WHERE event_type = 'AppointmentRescheduled'
ORDER BY created_at DESC
LIMIT 1;
```

**Expected Result:** `status = 'PROCESSED'`

#### 6. Verify SMS Received

**Expected SMS content:**
```
Twoja wizyta została przełożona:
❌ Poprzednia data: 15.02.2026 o 14:00
✅ Nowa data: 17.02.2026 o 10:00
🏢 Usługa: Konsultacja prawna
📞 Kontakt: +48123456789
```

### Success Criteria

- [x] API returned 200 OK
- [x] Event appeared in `outbox_messages` with `status = PENDING`
- [x] After 10 seconds, status changed to `PROCESSED`
- [x] n8n execution log shows successful SMS send
- [x] Test phone number received SMS with old and new times

---

## Test Scenario 3: Appointment Cancelled → SMS Sent

### Objective
Verify that cancelling an appointment triggers an SMS notification.

### Steps

#### 1. Cancel Appointment via API

```bash
curl -X PUT http://localhost:8080/api/v1/appointments/{appointmentId}/cancel \
  -H "Content-Type: application/json" \
  -H "X-Tenant-ID: 550e8400-e29b-41d4-a716-446655440000" \
  -d '{
    "reason": "Na życzenie klienta"
  }'
```

**Expected Response:** `200 OK` with cancelled appointment JSON

#### 2. Verify Event in Outbox

```sql
SELECT id, event_type, status, retry_count, created_at
FROM outbox_messages
WHERE event_type = 'AppointmentCancelled'
ORDER BY created_at DESC
LIMIT 1;
```

**Expected Result:** `status = 'PENDING'`

#### 3. Wait for Processing (10 seconds)

#### 4. Verify Status Changed

```sql
SELECT id, event_type, status, processed_at
FROM outbox_messages
WHERE event_type = 'AppointmentCancelled'
ORDER BY created_at DESC
LIMIT 1;
```

**Expected Result:** `status = 'PROCESSED'`

#### 5. Verify SMS Received

**Expected SMS content:**
```
Twoja wizyta została anulowana:
📅 Data: 17.02.2026 o 10:00
🏢 Usługa: Konsultacja prawna
❓ Powód: Na życzenie klienta
📞 Kontakt: +48123456789

Przepraszamy za niedogodności.
```

### Success Criteria

- [x] API returned 200 OK
- [x] Event appeared in `outbox_messages` with `status = PENDING`
- [x] After 10 seconds, status changed to `PROCESSED`
- [x] n8n execution log shows successful SMS send
- [x] Test phone number received cancellation SMS

---

## Test Scenario 4: n8n Webhook Down → Retry Logic

### Objective
Verify that the outbox processor retries failed webhook deliveries with exponential backoff.

### Steps

#### 1. Stop n8n Service

```bash
# If running via Docker
docker stop n8n

# If running as standalone process
# Kill the n8n process
```

#### 2. Create New Appointment

Use the same API call from Scenario 1 (change time to avoid conflicts).

#### 3. Verify Initial Failure

```sql
SELECT id, event_type, status, retry_count, scheduled_at, error_message
FROM outbox_messages
WHERE event_type = 'AppointmentCreated'
ORDER BY created_at DESC
LIMIT 1;
```

**Expected Result after first attempt (10s):**
- `status = 'FAILED'`
- `retry_count = 1`
- `scheduled_at = NOW() + 2 minutes` (2^0 = 1 minute, rounded to 2)
- `error_message` contains connection error

#### 4. Wait for Retry Attempts

Monitor the table every 2 minutes:

```sql
-- Check retry progression
SELECT id, event_type, status, retry_count, scheduled_at, error_message
FROM outbox_messages
WHERE event_type = 'AppointmentCreated'
ORDER BY created_at DESC
LIMIT 1;
```

**Expected Retry Schedule:**
- **Attempt 1 (immediate):** Fails, `retry_count = 1`, next retry in ~2 min
- **Attempt 2 (+2 min):** Fails, `retry_count = 2`, next retry in ~4 min
- **Attempt 3 (+4 min):** Fails, `retry_count = 3`, next retry in ~8 min
- **Attempt 4 (+8 min):** Fails, `retry_count = 4`, next retry in ~16 min
- **Attempt 5 (+16 min):** Fails, `retry_count = 5`, next retry in ~32 min
- **Max retries reached:** Status remains `FAILED`

#### 5. Restart n8n Service

```bash
# If running via Docker
docker start n8n

# Wait for n8n to be ready (check http://localhost:5678)
```

#### 6. Wait for Next Retry

The processor will attempt to send the message on the next scheduled retry.

#### 7. Verify Successful Delivery

```sql
SELECT id, event_type, status, retry_count, processed_at
FROM outbox_messages
WHERE event_type = 'AppointmentCreated'
ORDER BY created_at DESC
LIMIT 1;
```

**Expected Result:**
- `status = 'PROCESSED'`
- `retry_count` will show how many attempts were made before success
- `processed_at IS NOT NULL`

#### 8. Verify SMS Received

Check test phone number for delayed SMS delivery.

### Success Criteria

- [x] Initial send failed with `status = FAILED`
- [x] `retry_count` incremented on each attempt
- [x] `scheduled_at` increased exponentially (2^n minutes)
- [x] After n8n restart, message eventually processed
- [x] Final status = `PROCESSED`
- [x] SMS received after recovery

---

## Test Scenario 5: Invalid Phone Number → Error Handling

### Objective
Verify that invalid phone numbers are handled gracefully without blocking the queue.

### Steps

#### 1. Create Appointment with Invalid Phone

```bash
curl -X POST http://localhost:8080/api/v1/appointments \
  -H "Content-Type: application/json" \
  -H "X-Tenant-ID: 550e8400-e29b-41d4-a716-446655440000" \
  -d '{
    "tenantId": "550e8400-e29b-41d4-a716-446655440000",
    "customerId": "660e8400-e29b-41d4-a716-446655440001",
    "customerName": "Jan Testowy",
    "customerPhone": "invalid-phone",
    "customerEmail": "jan.testowy@example.com",
    "serviceType": {
      "name": "Konsultacja prawna",
      "durationMinutes": 60
    },
    "timeSlot": {
      "start": "2026-02-20T14:00:00",
      "durationMinutes": 60
    }
  }'
```

#### 2. Verify Twilio Rejects SMS

Check n8n execution log for Twilio error (e.g., "Invalid phone number").

#### 3. Verify Outbox Status

```sql
SELECT id, event_type, status, retry_count, error_message
FROM outbox_messages
WHERE event_type = 'AppointmentCreated'
ORDER BY created_at DESC
LIMIT 1;
```

**Expected Result:**
- `status = 'FAILED'` (after max retries)
- `error_message` contains Twilio error details

#### 4. Verify Queue Not Blocked

Create another appointment with valid phone number and verify it processes successfully.

### Success Criteria

- [x] Invalid phone number rejected by Twilio
- [x] Event marked as `FAILED` after retries
- [x] Error message logged
- [x] Other events continue processing normally

---

## Test Scenario 6: High Volume Load Test

### Objective
Verify that the system handles multiple concurrent appointment creations without SMS delays or failures.

### Steps

#### 1. Create 10 Appointments Rapidly

```bash
#!/bin/bash
for i in {1..10}; do
  curl -X POST http://localhost:8080/api/v1/appointments \
    -H "Content-Type: application/json" \
    -H "X-Tenant-ID: 550e8400-e29b-41d4-a716-446655440000" \
    -d "{
      \"tenantId\": \"550e8400-e29b-41d4-a716-446655440000\",
      \"customerId\": \"660e8400-e29b-41d4-a716-446655440001\",
      \"customerName\": \"Test User $i\",
      \"customerPhone\": \"+48987654321\",
      \"customerEmail\": \"test$i@example.com\",
      \"serviceType\": {
        \"name\": \"Konsultacja prawna\",
        \"durationMinutes\": 60
      },
      \"timeSlot\": {
        \"start\": \"2026-02-$(printf '%02d' $((10 + i)))T14:00:00\",
        \"durationMinutes\": 60
      }
    }" &
done
wait
```

#### 2. Verify All Events Created

```sql
SELECT COUNT(*) as total_events
FROM outbox_messages
WHERE event_type = 'AppointmentCreated'
AND created_at > NOW() - INTERVAL '1 minute';
```

**Expected Result:** `total_events = 10`

#### 3. Monitor Processing

```sql
-- Run every 10 seconds for 2 minutes
SELECT status, COUNT(*) as count
FROM outbox_messages
WHERE event_type = 'AppointmentCreated'
AND created_at > NOW() - INTERVAL '5 minutes'
GROUP BY status;
```

**Expected Result (after 2 minutes):**
- All events: `status = 'PROCESSED'`

#### 4. Verify SMS Delivery

Check test phone number for 10 SMS messages (may arrive out of order due to Twilio rate limits).

### Success Criteria

- [x] All 10 appointments created successfully
- [x] All 10 events processed within 2 minutes
- [x] All 10 SMS messages received
- [x] No `FAILED` status in outbox

---

## Database Verification Queries

### Check Outbox Queue Depth

```sql
-- How many messages are waiting to be sent?
SELECT COUNT(*) as pending_count
FROM outbox_messages
WHERE status = 'PENDING';
```

**Healthy:** 0-5 (depending on traffic)
**Warning:** 10-50 (processor may be slow)
**Critical:** >50 (investigate n8n availability or performance)

### Check Recent SMS Events

```sql
-- Last 10 SMS-related events
SELECT
  id,
  event_type,
  status,
  retry_count,
  created_at,
  processed_at,
  EXTRACT(EPOCH FROM (processed_at - created_at)) as processing_time_seconds
FROM outbox_messages
WHERE event_type IN ('AppointmentCreated', 'AppointmentRescheduled', 'AppointmentCancelled')
ORDER BY created_at DESC
LIMIT 10;
```

**Analyze:**
- `processing_time_seconds` should be 0-15 seconds (normal)
- If > 60 seconds, check n8n performance

### Check Failure Rate (Last Hour)

```sql
-- Percentage of failed SMS events in last hour
SELECT
  status,
  COUNT(*) as count,
  ROUND(100.0 * COUNT(*) / SUM(COUNT(*)) OVER(), 2) as percentage
FROM outbox_messages
WHERE created_at > NOW() - INTERVAL '1 hour'
AND event_type IN ('AppointmentCreated', 'AppointmentRescheduled', 'AppointmentCancelled')
GROUP BY status;
```

**Healthy:** `PROCESSED >= 95%`
**Warning:** `FAILED > 5%`
**Critical:** `FAILED > 20%`

### Find Stuck Messages (Pending > 5 minutes)

```sql
-- Messages that should have been processed but weren't
SELECT
  id,
  event_type,
  status,
  retry_count,
  created_at,
  scheduled_at,
  EXTRACT(EPOCH FROM (NOW() - created_at)) as age_seconds
FROM outbox_messages
WHERE status = 'PENDING'
AND created_at < NOW() - INTERVAL '5 minutes'
ORDER BY created_at ASC;
```

**Action:** Investigate why these messages are stuck (n8n down? network issue?)

### Check Retry Distribution

```sql
-- How many retries are typical before success?
SELECT
  retry_count,
  COUNT(*) as count
FROM outbox_messages
WHERE status = 'PROCESSED'
AND event_type IN ('AppointmentCreated', 'AppointmentRescheduled', 'AppointmentCancelled')
AND created_at > NOW() - INTERVAL '24 hours'
GROUP BY retry_count
ORDER BY retry_count;
```

**Healthy:** Most messages at `retry_count = 0` (no retries needed)
**Warning:** High `retry_count > 2` indicates frequent n8n issues

---

## Troubleshooting Guide

### Issue: SMS Not Received

**Possible Causes:**

1. **Twilio credentials invalid**
   - Verify `TWILIO_ACCOUNT_SID` and `TWILIO_AUTH_TOKEN` in n8n
   - Check Twilio console for authentication errors

2. **Invalid phone number format**
   - Ensure E.164 format: `+48987654321` (no spaces, dashes)
   - Check n8n execution log for Twilio error

3. **Twilio account suspended or out of credits**
   - Check Twilio console account status
   - Verify SMS balance

4. **Customer phone number opt-out**
   - Check if number is on Twilio opt-out list

**Debug Steps:**

```sql
-- Find the event
SELECT * FROM outbox_messages
WHERE event_type = 'AppointmentCreated'
ORDER BY created_at DESC LIMIT 1;

-- Check n8n execution log (UI)
-- Look for Twilio API error response
```

### Issue: Outbox Messages Stuck in PENDING

**Possible Causes:**

1. **n8n not running**
   ```bash
   curl http://localhost:5678
   # Should return n8n UI
   ```

2. **Webhook URL misconfigured**
   ```yaml
   # Check application.yml
   webhooks:
     base-url: http://localhost:5678/webhook  # Must match n8n webhook URL
   ```

3. **OutboxProcessor not running**
   ```sql
   -- Check if any messages are being processed
   SELECT COUNT(*) FROM outbox_messages WHERE processed_at > NOW() - INTERVAL '1 minute';
   ```

4. **Database connection issue**
   - Check application logs for database errors

**Debug Steps:**

1. Restart Virtual Secretary API
2. Verify n8n is accessible: `curl -X POST http://localhost:5678/webhook/test`
3. Check logs: `docker logs virtual-secretary-api`

### Issue: High Retry Count

**Possible Causes:**

1. **n8n intermittently down**
   - Check n8n uptime/health
   - Add monitoring/alerting

2. **Twilio API rate limiting**
   - Reduce send rate
   - Upgrade Twilio plan

3. **Network issues**
   - Check latency: `ping localhost`
   - Check DNS resolution

**Debug Steps:**

```sql
-- Find messages with high retry count
SELECT id, event_type, retry_count, error_message, scheduled_at
FROM outbox_messages
WHERE retry_count > 3
ORDER BY created_at DESC;
```

---

## Performance Benchmarks

### Expected Metrics

| Metric | Target | Warning | Critical |
|--------|--------|---------|----------|
| SMS delivery time (P50) | < 5s | 5-15s | > 15s |
| SMS delivery time (P95) | < 15s | 15-30s | > 30s |
| Outbox processing success rate | > 98% | 95-98% | < 95% |
| Average retry count | < 0.1 | 0.1-0.5 | > 0.5 |
| Queue depth (pending messages) | < 10 | 10-50 | > 50 |

### Monitoring Queries (Run Periodically)

```sql
-- Real-time dashboard query (run every 5 seconds)
SELECT
  (SELECT COUNT(*) FROM outbox_messages WHERE status = 'PENDING') as pending,
  (SELECT COUNT(*) FROM outbox_messages WHERE status = 'FAILED' AND created_at > NOW() - INTERVAL '1 hour') as failed_last_hour,
  (SELECT AVG(EXTRACT(EPOCH FROM (processed_at - created_at)))
   FROM outbox_messages
   WHERE status = 'PROCESSED'
   AND created_at > NOW() - INTERVAL '5 minutes') as avg_processing_time_seconds;
```

---

## Post-Testing Cleanup

After completing all tests:

```sql
-- Delete test outbox messages
DELETE FROM outbox_messages
WHERE created_at < NOW() - INTERVAL '1 day';

-- Delete test appointments
DELETE FROM appointments
WHERE customer_id = '660e8400-e29b-41d4-a716-446655440001';

-- Delete test customer
DELETE FROM customers
WHERE id = '660e8400-e29b-41d4-a716-446655440001';

-- Delete test tenant (optional)
DELETE FROM tenants
WHERE id = '550e8400-e29b-41d4-a716-446655440000';
```

---

## Summary Checklist

After completing all tests, verify:

- [ ] **Scenario 1 (Created):** SMS sent successfully
- [ ] **Scenario 2 (Rescheduled):** SMS sent with old/new times
- [ ] **Scenario 3 (Cancelled):** SMS sent with cancellation details
- [ ] **Scenario 4 (Retry Logic):** Events retried and eventually succeeded
- [ ] **Scenario 5 (Invalid Phone):** Errors handled gracefully
- [ ] **Scenario 6 (Load Test):** System handled 10 concurrent appointments
- [ ] **Database Queries:** All verification queries returned expected results
- [ ] **Performance:** Metrics within target ranges
- [ ] **Cleanup:** Test data removed from database

---

## Next Steps

Once all tests pass:

1. ✅ Deploy to staging environment
2. ✅ Run full test suite in staging
3. ✅ Monitor SMS delivery for 24 hours
4. ✅ Set up production monitoring (Prometheus/Grafana)
5. ✅ Configure alerts for high failure rates
6. ✅ Deploy to production with gradual rollout

## References

- [n8n Workflow Specification](./etap-11.3-n8n-workflow-spec.md)
- [Etap 11.1: Event Publishing](./etap-11.1-event-publishing-summary.md)
- [Etap 11.2: Outbox Pattern](./etap-11.2-outbox-pattern.md)
