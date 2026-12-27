ALTER TABLE events
    ADD COLUMN visibility VARCHAR(20)
        NOT NULL DEFAULT 'PRIVATE';

ALTER TABLE events
    ADD CONSTRAINT chk_event_visibility
        CHECK (visibility IN ('PUBLIC', 'PRIVATE'));