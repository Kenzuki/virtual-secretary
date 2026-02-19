ALTER TABLE calls ADD COLUMN recording_sid VARCHAR(64);
CREATE INDEX idx_calls_recording_sid ON calls(recording_sid);
