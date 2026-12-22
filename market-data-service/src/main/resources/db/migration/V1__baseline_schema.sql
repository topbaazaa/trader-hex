CREATE TABLE IF NOT EXISTS stocks (
    symbol VARCHAR(20) NOT NULL,
    asset_type VARCHAR(20) NOT NULL,
    currency VARCHAR(10) NOT NULL,
    name VARCHAR(120) NOT NULL,
    previous_close DECIMAL(19,4) NOT NULL,
    price DECIMAL(19,4) NOT NULL,
    sector VARCHAR(60) NOT NULL,
    status VARCHAR(20) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    volume BIGINT NOT NULL,
    PRIMARY KEY (symbol)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS watchlists (
    user_id VARCHAR(36) NOT NULL,
    symbol VARCHAR(20) NOT NULL,
    PRIMARY KEY (user_id, symbol)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
