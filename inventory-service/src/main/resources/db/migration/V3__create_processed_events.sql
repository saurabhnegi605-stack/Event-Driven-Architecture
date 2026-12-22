CREATE TABLE processed_events (
                                  id           BIGINT AUTO_INCREMENT PRIMARY KEY,
                                  event_id     VARCHAR(64) NOT NULL,
                                  processed_at DATETIME(6) NOT NULL,
                                  CONSTRAINT uk_processed_events_event_id UNIQUE (event_id)
);