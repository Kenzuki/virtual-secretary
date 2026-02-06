# Etap 11.3: n8n Workflow Specification for SMS Notifications

## Overview

This document specifies how to configure n8n workflows to receive appointment events from Virtual Secretary and send SMS confirmations via Twilio.

## Architecture

```
Virtual Secretary (Java)
  └─> OutboxProcessor (every 10s)
      └─> HttpWebhookSender
          └─> POST http://localhost:5678/webhook/{tenantId}
              └─> n8n Workflow
                  └─> Parse Event
                      └─> Format SMS Message
                          └─> Twilio SMS API
                              └─> Customer receives SMS
```

## Webhook Endpoint Configuration

### Endpoint URL Pattern

```
POST http://localhost:5678/webhook/{tenantId}
```

- **Production:** Replace `localhost:5678` with your n8n instance URL
- **tenantId:** Dynamic path parameter (UUID) identifying the tenant

### Request Headers

```http
Content-Type: application/json
X-Tenant-ID: {tenantId}
X-Event-Type: AppointmentCreated | AppointmentRescheduled | AppointmentCancelled
```

### Request Payload Format

```json
{
  "event_type": "AppointmentCreated",
  "tenant_id": "550e8400-e29b-41d4-a716-446655440000",
  "data": "{\"appointmentId\":\"...\",\"tenantId\":\"...\",\"customerId\":\"...\",\"serviceType\":{\"name\":\"Konsultacja prawna\",\"durationMinutes\":60},\"timeSlot\":{\"start\":\"2026-02-10T14:00:00\",\"durationMinutes\":60},\"customerName\":\"Jan Kowalski\",\"customerPhone\":\"+48123456789\",\"occurredAt\":\"2026-02-06T10:30:00Z\"}"
}
```

**Note:** The `data` field contains a JSON-encoded string (not a nested object). You must parse it within the n8n workflow.

## Event Payload Schemas

### AppointmentCreated Event

```json
{
  "appointmentId": "uuid",
  "tenantId": "uuid",
  "customerId": "uuid",
  "serviceType": {
    "name": "Konsultacja prawna",
    "durationMinutes": 60
  },
  "timeSlot": {
    "start": "2026-02-10T14:00:00",
    "durationMinutes": 60
  },
  "customerName": "Jan Kowalski",
  "customerPhone": "+48123456789",
  "occurredAt": "2026-02-06T10:30:00Z"
}
```

**SMS Data Mapping:**
- Customer phone: `customerPhone`
- Customer name: `customerName`
- Service name: `serviceType.name`
- Date/Time: `timeSlot.start` (ISO 8601 format)
- Duration: `timeSlot.durationMinutes`

### AppointmentRescheduled Event

```json
{
  "appointmentId": "uuid",
  "tenantId": "uuid",
  "customerId": "uuid",
  "serviceType": {
    "name": "Konsultacja prawna",
    "durationMinutes": 60
  },
  "oldTimeSlot": {
    "start": "2026-02-10T14:00:00",
    "durationMinutes": 60
  },
  "newTimeSlot": {
    "start": "2026-02-12T10:00:00",
    "durationMinutes": 60
  },
  "customerName": "Jan Kowalski",
  "customerPhone": "+48123456789",
  "occurredAt": "2026-02-06T11:00:00Z"
}
```

**SMS Data Mapping:**
- Old date/time: `oldTimeSlot.start`
- New date/time: `newTimeSlot.start`
- Other fields: same as AppointmentCreated

### AppointmentCancelled Event

```json
{
  "appointmentId": "uuid",
  "tenantId": "uuid",
  "customerId": "uuid",
  "serviceType": {
    "name": "Konsultacja prawna",
    "durationMinutes": 60
  },
  "timeSlot": {
    "start": "2026-02-10T14:00:00",
    "durationMinutes": 60
  },
  "customerName": "Jan Kowalski",
  "customerPhone": "+48123456789",
  "reason": "Customer request",
  "occurredAt": "2026-02-06T12:00:00Z"
}
```

## SMS Message Templates (Polish)

### AppointmentCreated Template

```
Witamy! Twoja wizyta została zarezerwowana:
📅 Data: {date} o {time}
🏢 Usługa: {serviceName}
⏱️ Czas trwania: {duration} min
📞 Kontakt: {tenantPhone}

Do zobaczenia!
```

**Example:**
```
Witamy! Twoja wizyta została zarezerwowana:
📅 Data: 10.02.2026 o 14:00
🏢 Usługa: Konsultacja prawna
⏱️ Czas trwania: 60 min
📞 Kontakt: +48123456789

Do zobaczenia!
```

### AppointmentRescheduled Template

```
Twoja wizyta została przełożona:
❌ Poprzednia data: {oldDate} o {oldTime}
✅ Nowa data: {newDate} o {newTime}
🏢 Usługa: {serviceName}
📞 Kontakt: {tenantPhone}
```

**Example:**
```
Twoja wizyta została przełożona:
❌ Poprzednia data: 10.02.2026 o 14:00
✅ Nowa data: 12.02.2026 o 10:00
🏢 Usługa: Konsultacja prawna
📞 Kontakt: +48123456789
```

### AppointmentCancelled Template

```
Twoja wizyta została anulowana:
📅 Data: {date} o {time}
🏢 Usługa: {serviceName}
❓ Powód: {reason}
📞 Kontakt: {tenantPhone}

Przepraszamy za niedogodności.
```

**Example:**
```
Twoja wizyta została anulowana:
📅 Data: 10.02.2026 o 14:00
🏢 Usługa: Konsultacja prawna
❓ Powód: Na życzenie klienta
📞 Kontakt: +48123456789

Przepraszamy za niedogodności.
```

## n8n Workflow Setup

### Step-by-Step Configuration

#### 1. Create New Workflow

1. Log in to n8n (default: http://localhost:5678)
2. Click **"New Workflow"**
3. Name it: **"Virtual Secretary - SMS Notifications"**

#### 2. Add Webhook Trigger Node

1. Add **"Webhook"** node
2. Configure:
   - **HTTP Method:** POST
   - **Path:** `webhook/:tenantId`
   - **Response Mode:** "On Received"
   - **Response Code:** 200
3. Save and activate workflow to get webhook URL

#### 3. Add Function Node: Parse Event Data

1. Add **"Code"** node after webhook
2. Name: "Parse Event Data"
3. JavaScript code:

```javascript
// Parse the nested JSON string in 'data' field
const webhookBody = $input.item.json.body;
const eventData = JSON.parse(webhookBody.data);

// Extract event type and tenant ID
const eventType = webhookBody.event_type;
const tenantId = webhookBody.tenant_id;

// Return parsed data
return {
  json: {
    eventType: eventType,
    tenantId: tenantId,
    appointmentId: eventData.appointmentId,
    customerId: eventData.customerId,
    customerName: eventData.customerName,
    customerPhone: eventData.customerPhone,
    serviceName: eventData.serviceType.name,
    timeSlot: eventData.timeSlot,
    oldTimeSlot: eventData.oldTimeSlot,
    newTimeSlot: eventData.newTimeSlot,
    reason: eventData.reason,
    occurredAt: eventData.occurredAt
  }
};
```

#### 4. Add Switch Node: Route by Event Type

1. Add **"Switch"** node
2. Mode: "Rules"
3. Configure routes:
   - **Route 1:** `{{ $json.eventType }}` equals `AppointmentCreated`
   - **Route 2:** `{{ $json.eventType }}` equals `AppointmentRescheduled`
   - **Route 3:** `{{ $json.eventType }}` equals `AppointmentCancelled`

#### 5. Add Function Node: Format SMS for AppointmentCreated

1. Connect to Route 1
2. Add **"Code"** node
3. Name: "Format SMS - Created"
4. JavaScript code:

```javascript
const data = $input.item.json;

// Parse ISO datetime
const startDateTime = new Date(data.timeSlot.start);
const dateStr = startDateTime.toLocaleDateString('pl-PL', {
  day: '2-digit',
  month: '2-digit',
  year: 'numeric'
});
const timeStr = startDateTime.toLocaleTimeString('pl-PL', {
  hour: '2-digit',
  minute: '2-digit'
});

// TODO: Replace with actual tenant phone (fetch from database or config)
const tenantPhone = "+48123456789";

// Format message
const message = `Witamy! Twoja wizyta została zarezerwowana:
📅 Data: ${dateStr} o ${timeStr}
🏢 Usługa: ${data.serviceName}
⏱️ Czas trwania: ${data.timeSlot.durationMinutes} min
📞 Kontakt: ${tenantPhone}

Do zobaczenia!`;

return {
  json: {
    to: data.customerPhone,
    message: message
  }
};
```

#### 6. Add Function Node: Format SMS for AppointmentRescheduled

1. Connect to Route 2
2. Add **"Code"** node
3. Name: "Format SMS - Rescheduled"
4. JavaScript code:

```javascript
const data = $input.item.json;

// Parse old datetime
const oldDateTime = new Date(data.oldTimeSlot.start);
const oldDateStr = oldDateTime.toLocaleDateString('pl-PL', {
  day: '2-digit',
  month: '2-digit',
  year: 'numeric'
});
const oldTimeStr = oldDateTime.toLocaleTimeString('pl-PL', {
  hour: '2-digit',
  minute: '2-digit'
});

// Parse new datetime
const newDateTime = new Date(data.newTimeSlot.start);
const newDateStr = newDateTime.toLocaleDateString('pl-PL', {
  day: '2-digit',
  month: '2-digit',
  year: 'numeric'
});
const newTimeStr = newDateTime.toLocaleTimeString('pl-PL', {
  hour: '2-digit',
  minute: '2-digit'
});

// TODO: Replace with actual tenant phone
const tenantPhone = "+48123456789";

// Format message
const message = `Twoja wizyta została przełożona:
❌ Poprzednia data: ${oldDateStr} o ${oldTimeStr}
✅ Nowa data: ${newDateStr} o ${newTimeStr}
🏢 Usługa: ${data.serviceName}
📞 Kontakt: ${tenantPhone}`;

return {
  json: {
    to: data.customerPhone,
    message: message
  }
};
```

#### 7. Add Function Node: Format SMS for AppointmentCancelled

1. Connect to Route 3
2. Add **"Code"** node
3. Name: "Format SMS - Cancelled"
4. JavaScript code:

```javascript
const data = $input.item.json;

// Parse datetime
const startDateTime = new Date(data.timeSlot.start);
const dateStr = startDateTime.toLocaleDateString('pl-PL', {
  day: '2-digit',
  month: '2-digit',
  year: 'numeric'
});
const timeStr = startDateTime.toLocaleTimeString('pl-PL', {
  hour: '2-digit',
  minute: '2-digit'
});

// TODO: Replace with actual tenant phone
const tenantPhone = "+48123456789";

// Format message
const message = `Twoja wizyta została anulowana:
📅 Data: ${dateStr} o ${timeStr}
🏢 Usługa: ${data.serviceName}
❓ Powód: ${data.reason}
📞 Kontakt: ${tenantPhone}

Przepraszamy za niedogodności.`;

return {
  json: {
    to: data.customerPhone,
    message: message
  }
};
```

#### 8. Add Twilio SMS Node

1. Add **"Twilio"** node (or **"HTTP Request"** node if using Twilio API directly)
2. Merge all three format nodes into this single SMS sender
3. Configure Twilio credentials:
   - **Account SID:** Your Twilio Account SID
   - **Auth Token:** Your Twilio Auth Token
4. Node settings:
   - **Operation:** Send SMS
   - **From (Phone Number):** `{{ $env.TWILIO_SMS_FROM_NUMBER }}`
   - **To (Phone Number):** `{{ $json.to }}`
   - **Message:** `{{ $json.message }}`

**Alternative: HTTP Request Node (if Twilio node not available):**

```
Method: POST
URL: https://api.twilio.com/2010-04-01/Accounts/{AccountSID}/Messages.json
Authentication: Basic Auth
  Username: {TWILIO_ACCOUNT_SID}
  Password: {TWILIO_AUTH_TOKEN}
Body Content Type: Form-Data
Body Parameters:
  From: {{ $json.from }}
  To: {{ $json.to }}
  Body: {{ $json.message }}
```

#### 9. Add Error Handling (Optional but Recommended)

1. Add **"Error Trigger"** node to catch failures
2. Add **"HTTP Request"** node to log error (e.g., send to logging service)
3. Add **"Set"** node to format error details

### Testing the Workflow

1. **Enable workflow** (toggle at top right)
2. **Copy webhook URL** from Webhook node
3. **Update application.yml** with webhook URL:
   ```yaml
   webhooks:
     base-url: http://localhost:5678/webhook
   ```
4. **Test with curl:**

```bash
curl -X POST http://localhost:5678/webhook/550e8400-e29b-41d4-a716-446655440000 \
  -H "Content-Type: application/json" \
  -H "X-Tenant-ID: 550e8400-e29b-41d4-a716-446655440000" \
  -H "X-Event-Type: AppointmentCreated" \
  -d '{
    "event_type": "AppointmentCreated",
    "tenant_id": "550e8400-e29b-41d4-a716-446655440000",
    "data": "{\"appointmentId\":\"123e4567-e89b-12d3-a456-426614174000\",\"tenantId\":\"550e8400-e29b-41d4-a716-446655440000\",\"customerId\":\"660e8400-e29b-41d4-a716-446655440001\",\"serviceType\":{\"name\":\"Konsultacja prawna\",\"durationMinutes\":60},\"timeSlot\":{\"start\":\"2026-02-10T14:00:00\",\"durationMinutes\":60},\"customerName\":\"Jan Kowalski\",\"customerPhone\":\"+48123456789\",\"occurredAt\":\"2026-02-06T10:30:00Z\"}"
  }'
```

5. **Verify:**
   - n8n execution log shows success
   - SMS received on test phone number

## Environment Variables

Set these in n8n settings or Docker environment:

```bash
TWILIO_ACCOUNT_SID=ACxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxx
TWILIO_AUTH_TOKEN=your_auth_token_here
TWILIO_SMS_FROM_NUMBER=+48123456789
```

## Production Considerations

### 1. Tenant-Specific Phone Numbers

Replace hardcoded `tenantPhone` with database lookup:

```javascript
// Add HTTP Request node before SMS formatter
// Fetch tenant details from Virtual Secretary API
const tenantResponse = await fetch(`http://api-gateway:8080/api/v1/tenants/${data.tenantId}`);
const tenant = await tenantResponse.json();
const tenantPhone = tenant.phoneNumber;
```

### 2. Rate Limiting

Twilio enforces rate limits:
- **Free tier:** 1 SMS/second
- **Paid tier:** Configurable (100+ SMS/second)

Add **"Wait"** node between batch sends if needed.

### 3. Error Handling & Retries

- n8n automatically retries failed HTTP requests (configurable)
- Add **"Error Trigger"** workflow for dead letter queue
- Log failures to database or monitoring service

### 4. Multi-Language Support

Detect customer language from tenant settings:

```javascript
const locale = tenant.locale || 'pl-PL';
const messages = {
  'pl-PL': 'Witamy! Twoja wizyta...',
  'en-US': 'Welcome! Your appointment...'
};
const message = messages[locale];
```

### 5. SMS Delivery Tracking

Store SMS delivery status in database:

1. Add **"HTTP Request"** node after Twilio SMS
2. POST to Virtual Secretary API:
   ```json
   {
     "appointmentId": "uuid",
     "smsStatus": "sent",
     "twilioMessageSid": "SMxxxxxxxxx",
     "sentAt": "2026-02-06T10:30:00Z"
   }
   ```

### 6. Cost Optimization

- **Pre-flight validation:** Check if `customerPhone` is valid before sending
- **Deduplicate events:** Track sent SMSs to prevent duplicate sends (use Redis cache)
- **Opt-out handling:** Maintain opt-out list to skip unsubscribed customers

## Troubleshooting

### Webhook Not Receiving Events

1. Check `outbox_messages` table: `SELECT * FROM outbox_messages WHERE status = 'FAILED'`
2. Verify `webhooks.base-url` in `application.yml`
3. Check n8n logs: `docker logs n8n`
4. Test webhook URL with curl (see above)

### SMS Not Sending

1. Check n8n execution log (click on workflow run)
2. Verify Twilio credentials
3. Check Twilio console for error messages
4. Verify customer phone number format (E.164: `+48123456789`)

### Performance Issues

1. Check n8n resource usage: `docker stats n8n`
2. Scale n8n horizontally (multiple instances with load balancer)
3. Add queue depth monitoring: `SELECT COUNT(*) FROM outbox_messages WHERE status = 'PENDING'`

## Next Steps

1. ✅ Set up n8n workflow following this guide
2. ✅ Test with all three event types
3. ✅ Monitor SMS delivery for first week
4. 🔄 Add email notifications (duplicate workflow, swap Twilio for SMTP)
5. 🔄 Implement two-way SMS (Twilio incoming webhook → Virtual Secretary)
6. 🔄 Add appointment reminders (24h before, 1h before)

## References

- [n8n Documentation](https://docs.n8n.io/)
- [Twilio SMS API](https://www.twilio.com/docs/sms/api)
- [Virtual Secretary Etap 11.1 (Event Publishing)](./etap-11.1-event-publishing-summary.md)
- [Virtual Secretary Etap 11.2 (Outbox Pattern)](./docs/etap-11.2-outbox-pattern.md)
