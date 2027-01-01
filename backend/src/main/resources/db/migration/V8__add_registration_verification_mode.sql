ALTER TABLE events
ADD COLUMN registration_verification_mode VARCHAR(20)
NOT NULL DEFAULT 'NONE';

ALTER TABLE events
ADD CONSTRAINT chk_event_registration_verification_mode
CHECK (registration_verification_mode IN ('NONE', 'MANUAL'));