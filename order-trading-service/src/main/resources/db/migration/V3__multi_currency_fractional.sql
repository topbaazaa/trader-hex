ALTER TABLE orders
    MODIFY COLUMN quantity DECIMAL(19,8) NOT NULL,
    ADD COLUMN filled_quantity DECIMAL(19,8) NOT NULL DEFAULT 0.00000000 AFTER quantity,
    ADD COLUMN market ENUM('SET', 'US') NOT NULL DEFAULT 'US' AFTER symbol,
    ADD COLUMN currency ENUM('THB', 'USD') NOT NULL DEFAULT 'USD' AFTER market,
    ADD COLUMN requested_amount DECIMAL(19,4) NULL AFTER currency;

UPDATE orders
SET market = 'SET', currency = 'THB'
WHERE symbol IN ('DELTA', 'PTT', 'ADVANC', 'KBANK', 'BBL', 'KTB', 'AOT', 'GULF', 'SCB', 'TRUE');

UPDATE orders
SET filled_quantity = quantity
WHERE status = 'MATCHED';

ALTER TABLE order_executions
    MODIFY COLUMN executed_qty DECIMAL(19,8) NOT NULL;
