-- Upgrade wallets table to multi-currency (THB & USD per user)
ALTER TABLE wallets
    DROP PRIMARY KEY,
    ADD COLUMN id VARCHAR(36) NOT NULL DEFAULT '' FIRST;

UPDATE wallets SET id = UUID() WHERE id = '';

ALTER TABLE wallets
    MODIFY COLUMN id VARCHAR(36) NOT NULL,
    MODIFY COLUMN currency ENUM('THB', 'USD') NOT NULL DEFAULT 'THB',
    ADD PRIMARY KEY (id),
    ADD UNIQUE KEY uk_wallets_user_currency (user_id, currency);

-- Upgrade ledger_entries to track currency and FX conversion rate
ALTER TABLE ledger_entries
    ADD COLUMN currency ENUM('THB', 'USD') NOT NULL DEFAULT 'USD' AFTER entry_type,
    ADD COLUMN fx_rate DECIMAL(19,4) NULL AFTER balance_after;
