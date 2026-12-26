ALTER TABLE events
    ADD COLUMN created_by BIGINT;

ALTER TABLE events
    ADD CONSTRAINT fk_events_created_by
        FOREIGN KEY (created_by)
            REFERENCES users(id);

CREATE INDEX idx_events_created_by
    ON events(created_by);