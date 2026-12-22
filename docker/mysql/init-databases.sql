CREATE DATABASE IF NOT EXISTS auth_db CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE DATABASE IF NOT EXISTS market_db CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE DATABASE IF NOT EXISTS order_db CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE DATABASE IF NOT EXISTS wallet_db CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE DATABASE IF NOT EXISTS portfolio_db CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE DATABASE IF NOT EXISTS corp_action_db CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;

CREATE USER IF NOT EXISTS 'stockapp'@'%' IDENTIFIED BY 'stockpass';
GRANT ALL PRIVILEGES ON auth_db.* TO 'stockapp'@'%';
GRANT ALL PRIVILEGES ON market_db.* TO 'stockapp'@'%';
GRANT ALL PRIVILEGES ON order_db.* TO 'stockapp'@'%';
GRANT ALL PRIVILEGES ON wallet_db.* TO 'stockapp'@'%';
GRANT ALL PRIVILEGES ON portfolio_db.* TO 'stockapp'@'%';
GRANT ALL PRIVILEGES ON corp_action_db.* TO 'stockapp'@'%';
FLUSH PRIVILEGES;
