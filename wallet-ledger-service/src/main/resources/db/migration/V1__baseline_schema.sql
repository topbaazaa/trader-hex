CREATE TABLE IF NOT EXISTS wallets (
    user_id VARCHAR(36) NOT NULL,
    available_balance DECIMAL(19,4) NOT NULL,
    currency VARCHAR(10) NOT NULL,
    locked_balance DECIMAL(19,4) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    version BIGINT NOT NULL,
    PRIMARY KEY (user_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS ledger_entries (
    id VARCHAR(36) NOT NULL,
    amount DECIMAL(19,4) NOT NULL,
    balance_after DECIMAL(19,4) NOT NULL,
    balance_before DECIMAL(19,4) NOT NULL,
    created_at DATETIME(6) NOT NULL,
    description VARCHAR(255) NOT NULL,
    direction VARCHAR(10) NOT NULL,
    entry_type VARCHAR(30) NOT NULL,
    reference_id VARCHAR(64) NOT NULL,
    user_id VARCHAR(36) NOT NULL,
    PRIMARY KEY (id),
    KEY idx_ledger_user_created (user_id, created_at)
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
