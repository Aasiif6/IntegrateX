# IntegrateX

**Enterprise Integration & API Automation Platform**

A web application for managing API integrations, executing REST requests, monitoring transactions, recording responses, identifying failures and retrying them. It also receives webhooks and ships with local mock APIs so everything can be demonstrated offline.

## Tech stack

| Layer | Technology |
|---|---|
| Language / runtime | Java 27 |
| Framework | Spring Boot 4.2.0 (Spring Web MVC, Spring Data JPA, Jakarta Validation) |
| Persistence | Hibernate (managed by Spring Boot), MySQL 8 |
| Outgoing HTTP | Spring `RestClient` with connect and read timeouts |
| Frontend | HTML5, CSS3, vanilla JavaScript (Fetch API) |
| Tests | JUnit 5, Mockito, `MockRestServiceServer`, `@DataJpaTest` with H2 |
| Build | Maven |

## Features

- **Dashboard:** integration and transaction counts, success percentage, recent activity.
- **Integrations:** add, edit, delete, activate/deactivate; configure endpoint URL and HTTP method (GET or POST).
- **API execution:** send a JSON payload, capture the response, HTTP status code and execution time, and store a transaction.
- **Transaction monitoring:** history with search, SUCCESS/FAILED filter and a request/response viewer.
- **Failure management:** list failed transactions, retry manually, track retry count.
- **Webhooks:** receive JSON events, reject duplicate event IDs, track processing status.
- **Mock APIs:** deterministic local endpoints for payments, customers and orders.

## Prerequisites

- JDK 27
- MySQL Server 8.x running on `localhost:3306`
- Maven (Eclipse's embedded Maven is enough; a global `mvn` is not required)

## Setup

1. Create the database:

   ```sql
   CREATE DATABASE IF NOT EXISTS integratex_db
     CHARACTER SET utf8mb4
     COLLATE utf8mb4_unicode_ci;
   ```

2. Provide the database password through an environment variable. It is never stored in the source code.

   - **Windows (CMD):** `setx DB_PASSWORD "your-password"` then restart your IDE or terminal.
   - **Eclipse:** Run > Run Configurations > Java Application > IntegrateXApplication > Environment tab > add `DB_PASSWORD`.

3. Database settings are in `src/main/resources/application.properties` (user `root`, database `integratex_db`, schema mode `update`, which is for development only).

## Run

- **Eclipse:** right-click `IntegrateXApplication.java` > Run As > Java Application.
- **Maven:** Run As > Maven build, goal `spring-boot:run`.

Then open <http://localhost:8080>.

On first start the application inserts demo data (4 integrations, 5 transactions, 1 webhook event). It only does this when the tables are empty.

## REST API

| Method | Path | Description |
|---|---|---|
| POST | `/api/integrations` | Create an integration |
| GET | `/api/integrations` | List integrations |
| GET | `/api/integrations/{id}` | Get one integration |
| PUT | `/api/integrations/{id}` | Update (also activate/deactivate) |
| DELETE | `/api/integrations/{id}` | Delete an integration and its history |
| POST | `/api/integrations/{id}/execute` | Execute; body is the raw JSON payload |
| GET | `/api/transactions` | List; optional `?status=SUCCESS\|FAILED&search=text` |
| GET | `/api/transactions/{id}` | Get one transaction |
| GET | `/api/transactions/failed` | List failed transactions |
| POST | `/api/transactions/{id}/retry` | Retry a failed transaction |
| GET | `/api/dashboard/stats` | Dashboard statistics |
| POST | `/api/webhooks/receive` | Receive a webhook (`eventId` and `eventType` required) |
| GET | `/api/webhooks` | List received webhooks |
| POST | `/mock-api/payments` | Mock payment (amount over 100000 is declined with 422) |
| GET | `/mock-api/customers` | Mock customers (`?id=CUST-001` for one) |
| POST | `/mock-api/orders` | Mock order creation |

Errors use one JSON shape: `timestamp`, `status`, `error`, `message`, `path`, and `fieldErrors` for validation problems.

Status codes: 200 OK, 201 Created, 204 No Content, 400 invalid input, 404 not found, 409 duplicate, 500 unexpected error.

## Project structure

```
com.integratex
  IntegrateXApplication
  config       RestClientConfig, DataSeeder
  controller   Integration, Transaction, Dashboard, Webhook, MockApi controllers
  dto          request/response records, ApiError
  entity       Integration, Transaction, WebhookEvent and enums
  exception    custom exceptions, GlobalExceptionHandler
  repository   Spring Data JPA repositories
  service      Integration, Execution, Transaction, Dashboard, Webhook services
src/main/resources/static   index.html, css/, js/
```

## Testing

Run in Eclipse: right-click the project > Run As > JUnit Test. Tests use an in-memory H2 database or mocks, so they never touch MySQL.

| Test class | Covers |
|---|---|
| `IntegrationServiceTest` | Integration CRUD |
| `ExecutionServiceTest` | Successful execution, failed execution, retry |
| `WebhookServiceTest` | Duplicate webhook detection |
| `TransactionPersistenceTest` | Transaction persistence and queries |

## Verification status

Be honest about what has and has not been checked:

- [x] Application starts against MySQL 8.0.46 with Spring Boot 4.2.0 on Java 27.
- [x] `GET /api/dashboard/stats` returns the expected seed-data figures.
- [ ] Unit and persistence tests: not yet confirmed passing.
- [ ] Frontend pages and every endpoint exercised end to end.

Update these checkboxes as you verify each item.

## Known limitations

- Schema is managed by Hibernate `ddl-auto=update`, which is for development. A migration tool such as Flyway should replace it for production.
- There is no authentication or authorization.
- Retry updates the original transaction record, so earlier attempts' error text is overwritten (the retry count is kept).
- Executing an integration runs the HTTP call synchronously.