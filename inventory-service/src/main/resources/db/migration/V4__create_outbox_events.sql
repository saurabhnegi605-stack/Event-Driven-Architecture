CREATE TABLE outbox_events (
                               id           BIGINT AUTO_INCREMENT PRIMARY KEY,
                               event_id     VARCHAR(64)   NOT NULL,
                               aggregate_id VARCHAR(64)   NOT NULL,
                               topic        VARCHAR(100)  NOT NULL,
                               event_type   VARCHAR(50)   NOT NULL,
                               payload      VARCHAR(4000) NOT NULL,
                               created_at   DATETIME(6)   NOT NULL,
                               published_at DATETIME(6)   NULL
);

CREATE INDEX idx_outbox_unpublished ON outbox_events (published_at, id);