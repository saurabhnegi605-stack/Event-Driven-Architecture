CREATE TABLE inventory_items (
                                 id                 BIGINT AUTO_INCREMENT PRIMARY KEY,
                                 sku                VARCHAR(50) NOT NULL,
                                 available_quantity INT         NOT NULL,
                                 updated_at         DATETIME(6) NOT NULL,
                                 CONSTRAINT uk_inventory_sku UNIQUE (sku),
                                 CONSTRAINT chk_available_non_negative CHECK (available_quantity >= 0)
);