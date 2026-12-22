# HexaTrade — Stock Exchange Platform (Phase 1 MVP)

Microservices Stock Exchange Platform built with **Java 21 / Spring Boot 3.4.5**, **Hexagonal Architecture (Ports & Adapters)**, **MySQL 8 (Database-per-Service)**, **Redis 7**, **Apache Kafka (KRaft)**, and a **Mobile-First Dark Mode React + Tailwind CSS** frontend.

## Services & Ports

| Service | Port | Database | Responsibilities |
| :--- | :---: | :--- | :--- |
| `frontend-react` | `3000` (Docker) / `5173` (Vite) | — | Mobile-First Dark Mode UI, TradingView Lightweight Charts, Fast Order Sheet |
| `api-gateway` | `8080` | — | Routing, CORS, Redis Rate Limiting, JWT validation & blacklist check, anti-spoofing headers |
| `auth-user-service` | `8081` | `auth_db` | Register/Login, JWT Access/Refresh, RBAC, Trading PIN (BCrypt + Redis 3-attempt lock), JWT Blacklist |
| `market-data-service` | `8082` | `market_db` | Stocks, status flags (`ACTIVE`, `HALT`, `XD`, `CASH_BALANCE`), Redis Price Hash, Redis ZSET Rankings, Watchlist, simulated live price ticks |
| `order-trading-service` | `8083` | `order_db` | Market/Limit orders, Redis `Idempotency-Key`, sync PIN & stock check, Transactional Outbox + Kafka Saga coordinator |
| `wallet-ledger-service` | `8084` | `wallet_db` | Available/Locked balance, Deposit/Withdraw, `SELECT ... FOR UPDATE` + Redis Distributed Lock, Append-Only `ledger_entries` |
| `portfolio-service` | `8085` | `portfolio_db` | Holdings, Locked quantity, Weighted Average Cost, Kafka Saga consumers & Outbox |

## Quick Start (Docker Desktop)

```powershell
# Start full stack (MySQL + Redis + Kafka + 6 Microservices + React UI)
docker compose --profile full up -d --build

# Or start infrastructure only for local IDE development
docker compose --profile infra up -d
```

Open **http://localhost:3000** in your browser.

## Demo Credentials (Auto-Seeded)

- **Investor:** `demo@stockapp.io` / `Demo@1234`
- **Trading PIN:** `123456`
- **Seeded Balance:** `$25,000.00` (recorded as an immutable `DEPOSIT` entry in `ledger_entries`)
- **Seeded Holdings:** `NVDA (20)`, `AAPL (15)`, `SPY (8)`
- **Admin:** `admin@stockapp.io` / `Admin@1234` (PIN: `654321`) — can call `PATCH /api/market/stocks/{symbol}/status`
