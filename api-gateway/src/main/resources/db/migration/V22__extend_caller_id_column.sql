-- Extend caller_id columns to support client and SIP identifiers
-- Current: VARCHAR(20) - sufficient for E.164 (+15 digits max)
-- New: VARCHAR(100) - supports client:username (up to 72 chars) and sip:user@domain (up to 100 chars)

ALTER TABLE calls
    ALTER COLUMN caller_id TYPE VARCHAR(100);

ALTER TABLE conversations
    ALTER COLUMN caller_id TYPE VARCHAR(100);

-- Update comments for clarity
COMMENT ON COLUMN calls.caller_id IS 'Caller identifier: E.164 phone number (+48123456789), Twilio Client (client:username), or SIP address (sip:user@domain)';
COMMENT ON COLUMN conversations.caller_id IS 'Caller identifier: E.164 phone number (+48123456789), Twilio Client (client:username), or SIP address (sip:user@domain)';
