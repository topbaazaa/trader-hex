CREATE TABLE IF NOT EXISTS portfolio_history (
    id VARCHAR(36) NOT NULL,
    user_id VARCHAR(36) NOT NULL,
    event_type VARCHAR(20) NOT NULL,
    symbol VARCHAR(20) NOT NULL,
    market ENUM('SET', 'US') NOT NULL DEFAULT 'US',
    currency ENUM('THB', 'USD') NOT NULL DEFAULT 'USD',
    quantity DECIMAL(19,8) NOT NULL DEFAULT 0.00000000,
    price DECIMAL(19,4) NOT NULL DEFAULT 0.0000,
    fee_amount DECIMAL(19,4) NOT NULL DEFAULT 0.0000,
    realized_pnl DECIMAL(19,4) NULL,
    reference_id VARCHAR(64) NOT NULL,
    description VARCHAR(255) NOT NULL,
    occurred_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    KEY idx_portfolio_history_user_time (user_id, occurred_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- Seed sample historical activity for demo investor (idempotent)
INSERT IGNORE INTO portfolio_history (id, user_id, event_type, symbol, market, currency, quantity, price, fee_amount, realized_pnl, reference_id, description, occurred_at) VALUES
('hist-demo-0001', '11111111-1111-1111-1111-111111111111', 'BUY',      'NVDA',  'US',  'USD',  20.00000000, 124.5000, 3.7350,   NULL,     'seed-nvda-1',  'Initial buy 20 NVDA',                 DATE_SUB(UTC_TIMESTAMP(6), INTERVAL 14 DAY)),
('hist-demo-0002', '11111111-1111-1111-1111-111111111111', 'BUY',      'DELTA', 'SET', 'THB', 100.00000000, 165.0000, 24.7500,  NULL,     'seed-delta-1', 'Initial buy 100 DELTA',               DATE_SUB(UTC_TIMESTAMP(6), INTERVAL 10 DAY)),
('hist-demo-0003', '11111111-1111-1111-1111-111111111111', 'DIVIDEND', 'DELTA', 'SET', 'THB', 100.00000000,   4.5000,  0.0000, 450.0000, 'seed-div-1',   'Cash dividend 4.50 THB/share (XD)',   DATE_SUB(UTC_TIMESTAMP(6), INTERVAL 5 DAY)),
('hist-demo-0004', '11111111-1111-1111-1111-111111111111', 'BUY',      'PTT',   'SET', 'THB', 500.00000000,  35.0000, 26.2500,  NULL,     'seed-ptt-1',   'Initial buy 500 PTT',                 DATE_SUB(UTC_TIMESTAMP(6), INTERVAL 3 DAY));
