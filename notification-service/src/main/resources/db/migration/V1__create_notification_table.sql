CREATE TABLE notifications (
                               id         BIGINT AUTO_INCREMENT PRIMARY KEY,
                               order_id   BIGINT       NOT NULL,
                               event_id   VARCHAR(64)  NOT NULL,
                               recipient  VARCHAR(255) NOT NULL,
                               subject    VARCHAR(255) NOT NULL,
                               type       VARCHAR(30)  NOT NULL,
                               created_at DATETIME(6)  NOT NULL
);

CREATE INDEX idx_notifications_order_id ON notifications (order_id);