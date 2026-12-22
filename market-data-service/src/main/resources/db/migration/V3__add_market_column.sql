-- Add market classification column to stocks (SET vs US)
ALTER TABLE stocks
    ADD COLUMN market VARCHAR(10) NOT NULL DEFAULT 'US' AFTER asset_type,
    ADD KEY idx_stocks_market (market);

-- Update existing Thai stocks to SET / THB
UPDATE stocks
SET market = 'SET', currency = 'THB'
WHERE symbol IN ('DELTA', 'PTT', 'AOT', 'KBANK', 'ADVANC');

-- Seed additional popular SET stocks and SET Index (idempotent)
INSERT IGNORE INTO stocks (symbol, name, sector, asset_type, market, currency, price, previous_close, volume, trading_status, is_cash_balance_only, is_short_sell_eligible, par_value, version, updated_at) VALUES
('BBL',  'Bangkok Bank PCL',               'Banking',    'STOCK', 'SET', 'THB', 151.5000, 150.5000,  8500000, 'ACTIVE', FALSE, TRUE, 10.0000, 0, UTC_TIMESTAMP(6)),
('KTB',  'Krung Thai Bank PCL',            'Banking',    'STOCK', 'SET', 'THB',  21.4000,  21.2000, 28400000, 'ACTIVE', FALSE, TRUE,  5.1500, 0, UTC_TIMESTAMP(6)),
('GULF', 'Gulf Energy Development PCL',    'Energy',     'STOCK', 'SET', 'THB',  58.7500,  58.2500, 19200000, 'ACTIVE', FALSE, TRUE,  1.0000, 0, UTC_TIMESTAMP(6)),
('SCB',  'SCB X PCL',                      'Banking',    'STOCK', 'SET', 'THB', 117.0000, 116.5000,  9700000, 'ACTIVE', FALSE, TRUE, 10.0000, 0, UTC_TIMESTAMP(6)),
('TRUE', 'True Corporation PCL',           'Telecom',    'STOCK', 'SET', 'THB',  11.8000,  11.7000, 52300000, 'ACTIVE', FALSE, TRUE,  4.0000, 0, UTC_TIMESTAMP(6)),
('SET',  'SET Index',                      'Index',      'INDEX', 'SET', 'THB', 1400.0000, 1395.0000, 0,      'ACTIVE', FALSE, FALSE, 1.0000, 0, UTC_TIMESTAMP(6));
