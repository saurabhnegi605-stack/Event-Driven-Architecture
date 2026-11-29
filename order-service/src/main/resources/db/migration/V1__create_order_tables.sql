CREATE TABLE orders (
                        id             BIGINT AUTO_INCREMENT PRIMARY KEY,
                        customer_email VARCHAR(255)  NOT NULL,
                        status         VARCHAR(20)   NOT NULL,
                        total_amount   DECIMAL(12,2) NOT NULL,
                        created_at     DATETIME(6)   NOT NULL
);

CREATE TABLE order_items (
                             id         BIGINT AUTO_INCREMENT PRIMARY KEY,
                             order_id   BIGINT        NOT NULL,
                             sku        VARCHAR(50)   NOT NULL,
                             quantity   INT           NOT NULL,
                             unit_price DECIMAL(10,2) NOT NULL,
                             CONSTRAINT fk_order_items_order FOREIGN KEY (order_id) REFERENCES orders (id)
);

CREATE INDEX idx_orders_status ON orders (status);