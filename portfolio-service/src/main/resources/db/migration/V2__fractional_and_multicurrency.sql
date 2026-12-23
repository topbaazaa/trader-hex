-- Upgrade holdings to support fractional US shares, SET/US market, currency, and realized P&L
ALTER TABLE holdings
    MODIFY COLUMN quantity DECIMAL(19,8) NOT NULL,
    MODIFY COLUMN locked_quantity DECIMAL(19,8) NOT NULL,
    ADD COLUMN market ENUM('SET', 'US') NOT NULL DEFAULT 'US' AFTER symbol,
    ADD COLUMN currency ENUM('THB', 'USD') NOT NULL DEFAULT 'USD' AFTER market,
    ADD COLUMN realized_pnl DECIMAL(19,4) NOT NULL DEFAULT 0.0000 AFTER average_cost;

UPDATE holdings
SET market = 'SET', currency = 'THB'
WHERE symbol IN ('DELTA', 'PTT', 'ADVANC', 'KBANK', 'BBL', 'KTB', 'AOT', 'GULF', 'SCB', 'TRUE');

-- Seed sample Thai SET holdings for demo investor (idempotent)
INSERT IGNORE INTO holdings (symbol, user_id, market, currency, quantity, locked_quantity, average_cost, realized_pnl, updated_at, version) VALUES
('DELTA', '11111111-1111-1111-1111-111111111111', 'SET', 'THB', 100.00000000, 0.00000000, 165.0000, 0.0000, UTC_TIMESTAMP(6), 0),
('PTT',   '11111111-1111-1111-1111-111111111111', 'SET', 'THB', 500.00000000, 0.00000000,  35.0000, 0.0000, UTC_TIMESTAMP(6), 0);
