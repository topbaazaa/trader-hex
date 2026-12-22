-- Upgrade stocks table from symbol PK to surrogate id PK + sign posting columns
ALTER TABLE stocks
    DROP PRIMARY KEY,
    ADD COLUMN id BIGINT NOT NULL AUTO_INCREMENT FIRST,
    ADD PRIMARY KEY (id),
    ADD UNIQUE KEY uk_stocks_symbol (symbol),
    ADD COLUMN trading_status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    ADD COLUMN is_cash_balance_only BOOLEAN NOT NULL DEFAULT FALSE,
    ADD COLUMN is_short_sell_eligible BOOLEAN NOT NULL DEFAULT TRUE,
    ADD COLUMN par_value DECIMAL(19,4) NOT NULL DEFAULT 1.0000,
    ADD COLUMN version BIGINT NOT NULL DEFAULT 0;

-- Migrate legacy status values to normalized trading_status and flags
UPDATE stocks
SET trading_status = CASE
        WHEN status = 'HALT' THEN 'HALT'
        WHEN status = 'SUSPENDED' THEN 'SUSPENDED'
        WHEN status = 'PAUSED' THEN 'PAUSED'
        WHEN status = 'DELISTED' THEN 'DELISTED'
        ELSE 'ACTIVE'
    END,
    is_cash_balance_only = CASE
        WHEN status = 'CASH_BALANCE' THEN TRUE
        ELSE FALSE
    END;

-- Create stock_signs table linked to stocks.id
CREATE TABLE IF NOT EXISTS stock_signs (
    id BIGINT NOT NULL AUTO_INCREMENT,
    stock_id BIGINT NOT NULL,
    sign_code VARCHAR(10) NOT NULL,
    reason VARCHAR(255) NOT NULL,
    effective_date DATE NOT NULL,
    expiry_date DATE NULL,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    created_by VARCHAR(120) NOT NULL,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    KEY idx_stock_signs_stock_active (stock_id, is_active),
    CONSTRAINT fk_stock_signs_stock FOREIGN KEY (stock_id) REFERENCES stocks(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- Backfill initial stock signs from legacy status column
INSERT INTO stock_signs (stock_id, sign_code, reason, effective_date, is_active, created_by)
SELECT id, 'H', 'Migrated from legacy HALT status', CURRENT_DATE, TRUE, 'system-migration'
FROM stocks WHERE status = 'HALT';

INSERT INTO stock_signs (stock_id, sign_code, reason, effective_date, is_active, created_by)
SELECT id, 'XD', 'Migrated from legacy XD status', CURRENT_DATE, TRUE, 'system-migration'
FROM stocks WHERE status = 'XD';

INSERT INTO stock_signs (stock_id, sign_code, reason, effective_date, is_active, created_by)
SELECT id, 'T1', 'Migrated from legacy CASH_BALANCE status', CURRENT_DATE, TRUE, 'system-migration'
FROM stocks WHERE status = 'CASH_BALANCE';

-- Drop legacy status column now that trading_status and stock_signs hold the canonical state
ALTER TABLE stocks DROP COLUMN status;
