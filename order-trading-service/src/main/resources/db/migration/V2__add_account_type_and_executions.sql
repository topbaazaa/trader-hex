ALTER TABLE orders
    ADD COLUMN account_type VARCHAR(20) NOT NULL DEFAULT 'CASH_BALANCE',
    ADD COLUMN applied_signs_json JSON NULL,
    ADD COLUMN version BIGINT NOT NULL DEFAULT 0;

CREATE TABLE IF NOT EXISTS order_executions (
    id VARCHAR(36) NOT NULL,
    order_id VARCHAR(36) NOT NULL,
    executed_qty DECIMAL(19,4) NOT NULL,
    executed_price DECIMAL(19,4) NOT NULL,
    fee_amount DECIMAL(19,4) NOT NULL,
    vat_amount DECIMAL(19,4) NOT NULL,
    executed_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    KEY idx_order_executions_order (order_id),
    CONSTRAINT fk_order_executions_order FOREIGN KEY (order_id) REFERENCES orders(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
