\# Event Ledger System



\## Architecture Overview



Two microservices work together to process financial transaction events:



\*\*Event Gateway API\*\* — public-facing service that receives events,

enforces idempotency, stores event records locally, and calls the

Account Service to apply transactions.



\*\*Account Service\*\* — internal service that manages account balances

and transaction history. Only called by the Gateway.



Each service has its own H2 in-memory database and runs independently.



\---



\## Prerequisites



\- Java 17+

\- Maven 3.8+

\- Docker + Docker Compose (optional)



\---



\## How to Start Both Services



\### Option 1 — Docker Compose

```bash

cd event-ledger-2

docker-compose up --build

```



\### Option 2 — Manual (two terminals)



Terminal 1 — Account Service:

```bash

cd account-service

./mvnw spring-boot:run

```



Terminal 2 — Gateway:

```bash

cd gateway

./mvnw spring-boot:run

```



Gateway runs on http://localhost:8081

Account Service runs on http://localhost:8082



\---



\## How to Run Tests



Gateway tests:

```bash

cd gateway

./mvnw test

```



Account Service tests:

```bash

cd account-service

./mvnw test

```



\---



\## API Endpoints



\### Event Gateway (port 8081)

| Method | Endpoint | Description |

|--------|----------|-------------|

| POST | /events | Submit a transaction event |

| GET | /events/{id} | Get event by ID |

| GET | /events?account={id} | List events for account |

| GET | /health | Health check |



\### Account Service (port 8082)

| Method | Endpoint | Description |

|--------|----------|-------------|

| POST | /accounts/{id}/transactions | Apply transaction |

| GET | /accounts/{id}/balance | Get balance |

| GET | /accounts/{id} | Get account details |

| GET | /health | Health check |



\---



\## Resiliency Pattern — Circuit Breaker



I chose the \*\*Circuit Breaker\*\* pattern (Resilience4j) on the

Gateway → Account Service call because:



\- It \*\*fails fast\*\* when Account Service is down instead of

&#x20; hanging threads

\- After 50% failure rate over 5 calls, the circuit \*\*opens\*\*

&#x20; and returns 503 immediately

\- After 10 seconds, it enters \*\*half-open\*\* state and tests

&#x20; with 2 requests before fully closing

\- GET /events endpoints still work when circuit is open

&#x20; since they only use Gateway's local database



\---



\## Distributed Tracing



Each request gets a unique `X-Trace-Id` (UUID) generated at

the Gateway. This ID is:

\- Propagated to Account Service via `X-Trace-Id` HTTP header

\- Included in all log lines via MDC

\- Returned to the client in the response header



\---



\## Example Usage



Submit an event:

```bash

curl -X POST http://localhost:8081/events \\

&#x20; -H "Content-Type: application/json" \\

&#x20; -d '{

&#x20;   "eventId": "evt-001",

&#x20;   "accountId": "acct-123",

&#x20;   "type": "CREDIT",

&#x20;   "amount": 150.00,

&#x20;   "currency": "USD",

&#x20;   "eventTimestamp": "2026-05-15T14:02:11Z"

&#x20; }'

```



Check balance:

```bash

curl http://localhost:8082/accounts/acct-123/balance

```

