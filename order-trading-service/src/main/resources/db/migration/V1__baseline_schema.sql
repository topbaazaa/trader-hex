CREATE TABLE IF NOT EXISTS orders (
    id VARCHAR(36) NOT NULL,
    created_at DATETIME(6) NOT NULL,
    estimated_price DECIMAL(19,4) NOT NULL,
    executed_price DECIMAL(19,4) DEFAULT NULL,
    fee_amount DECIMAL(19,4) NOT NULL,
    idempotency_key VARCHAR(100) NOT NULL,
    limit_price DECIMAL(19,4) DEFAULT NULL,
    order_type VARCHAR(15) NOT NULL,
    quantity DECIMAL(19,4) NOT NULL,
    reject_reason VARCHAR(255) DEFAULT NULL,
    side VARCHAR(10) NOT NULL,
    status VARCHAR(20) NOT NULL,
    symbol VARCHAR(20) NOT NULL,
    total_amount DECIMAL(19,4) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    user_id VARCHAR(36) NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_order_user_idempotency (user_id, idempotency_key),
    KEY idx_orders_user_created (user_id, created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS outbox_events (
    id VARCHAR(36) NOT NULL,
    topic VARCHAR(120) NOT NULL,
    event_key VARCHAR(120) NOT NULL,
    payload TEXT NOT NULL,
    published BOOLEAN NOT NULL DEFAULT FALSE,
    created_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS processed_events (
    event_id VARCHAR(64) NOT NULL,
    processed_at DATETIME(6) NOT NULL,
    PRIMARY KEY (event_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
