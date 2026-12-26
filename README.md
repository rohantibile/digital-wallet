# Digital Wallet & Money Transfer System

Java 17, Spring Boot, Spring Security (JWT), Spring Data JPA, PostgreSQL, Flyway, React, Docker Compose, GitHub Actions.

A learning project. Top-up is mocked and no real money or payment gateway is involved.

## Run
    cp .env.example .env        # set JWT_SECRET
    docker compose up --build   # API on :8080
    cd frontend && npm install && npm run dev   # UI on http://localhost:5173

## Test
    cd backend && mvn test

## API
| Method | Path | Notes |
|---|---|---|
| POST | /api/auth/register, /api/auth/login | returns a JWT |
| GET | /api/wallet | balance |
| POST | /api/wallet/top-up | needs Idempotency-Key header |
| POST | /api/transfers | needs Idempotency-Key header |
| GET | /api/transactions?page=0&size=10 | own history |

## Design decisions
- Money is `BigDecimal` / `numeric(19,2)`.
- Wallet rows are locked with `SELECT ... FOR UPDATE`, lower id first, to prevent overspending and deadlocks.
- A unique (user, idempotency key) pair stops a retry from moving money twice.
- The database also rejects negative balances.

## Not included yet
Redis, rate limiting, refresh tokens, double-entry ledger, cloud deployment.
