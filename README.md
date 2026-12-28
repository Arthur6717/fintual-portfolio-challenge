# Fintual Portfolio Management Service

Challenge:
The portfolio management module of a personal investments app, built for a coding challenge. A `Portfolio` holds stocks (called here as `holdings`) and a target allocation (e.g. 40% META, 60% AAPL), and a **rebalance** functionality that says which stocks to sell and which to buy so that the portfolio matches that allocation.

There is no UI: the module is a REST API. It runs **on demand, one investor's portfolio per request**. The use cases are kept free of any per-request assumption, so a future batch job over N investors (or a daily notification) can reuse them as they are.

- Requirements: [`INITIAL_REQUIREMENTS.md`](./INITIAL_REQUIREMENTS.md) (FR-xxx and NFR-xxx IDs, cited in the Javadoc).
- Specification, plan and API contract: [`specs/001-portfolio-service-baseline/`](./specs/001-portfolio-service-baseline/).
- Architecture diagrams (C4, Mermaid and draw.io): [`docs/diagrams/`](./docs/diagrams/).
- Requirement → test mapping: [`docs/traceability.md`](./docs/traceability.md).
- LLM conversations used to build it: [`docs/llm-conversations/`](./docs/llm-conversations/) (the challenge specifies: 'Important: If you use LLMs that’s ok, but you must share the conversations').

## Two deliberate differences from the challenge wording

The challenge describes a `Portfolio` that holds `Stock` objects with a "current price" method, and a `rebalance` method on `Portfolio`. The design keeps the intent of both but places them differently, for these reasons.

### 1. A portfolio holds `Holding`s that refer to a stock by its ticker, not `Stock` objects with prices

Prices, units available in the market and the price history belong to **Market Data**, and they are shared by every investor. Copying them into each portfolio would duplicate that data, let it go stale, and couple Portfolio Management to Market Data's model. So a portfolio keeps only `Holding(ticker, quantity)` (FR-003, NFR-004).

The challenge's "current price method that receives the last available price" is the **Current Price** use case of Market Data (FR-006). It takes each stock's last close (FR-009), applies a simulated market variation and returns the current prices of a batch of tickers in one call.

### 2. The rebalance is a domain service, not a `Portfolio` method

The calculation needs a current price and a last close for every ticker, and those are not part of the portfolio. Putting it on `Portfolio` would make the entity depend on prices it does not own, or call out to fetch them. Instead:

- `RebalanceCalculator`, a pure domain service in `portfoliomanagement.domain`, takes the holdings, the target weights, the prices and the thresholds as plain values and returns a report;
- `GetRebalanceUseCase` loads the portfolio, fetches each ticker's prices once, and calls it.

`GetRebalancePort`, exposed as `GET /api/v1/portfolios/{id}/rebalance`, is the challenge's "rebalance method" as the API sees it. It is a **read-only simulation**: it never buys or sells (FR-007).

## Stack

Java 25, Spring Boot 4.2 (Web), springdoc-openapi (OpenAPI 3 and Swagger UI), Maven. Tests use JUnit Jupiter, Mockito, ArchUnit and Cucumber, with JaCoCo coverage. Logging is SLF4J/Logback. All data is in memory (NFR-001).

## Running it

With Docker:

```bash
docker build -t fintual-portfolio-srv .
docker run --rm --name fintual-portfolio-srv -p 8080:8080 fintual-portfolio-srv
```

Without Docker (JDK 25):

```bash
./mvnw spring-boot:run
```

At startup the service:

1. Generates a three-month closing price history for every NASDAQ-100 ticker (NFR-002) ‹‹as a general rule in this case, weekends are not excluded››;
2. Seeds 10 simulated investors, each with a balance, holdings and a target allocation (NFR-008).

Both are random on each start. To make them repeatable, set a seed:

```bash
./mvnw spring-boot:run -Dspring-boot.run.arguments=--simulation.random-seed=42
docker run --rm -p 8080:8080 fintual-portfolio-srv --simulation.random-seed=42
```

## API

- Swagger UI: <http://localhost:8080/swagger-ui.html>
- OpenAPI document: <http://localhost:8080/v3/api-docs>
- Contract: [`contracts/openapi.yaml`](./specs/001-portfolio-service-baseline/contracts/openapi.yaml)

| Method and path | What it does | Success |
|---|---|---|
| `POST /api/v1/investors` | Creates an investor (name, initial balance), with its account and portfolio; returns the three ids (FR-001–FR-003) | 201 |
| `GET /api/v1/investors` | Every investor, seeded and created, with its account and portfolio ids, ordered by name, then id (FR-013) | 200 |
| `POST /api/v1/accounts/{accountId}/deposits` | Deposits money into the account's `GOVT` balance; not idempotent (FR-012) | 201 |
| `GET /api/v1/portfolios/{portfolioId}` | Holdings (ticker and quantity) and the `GOVT` balance (FR-003) | 200 |
| `POST /api/v1/portfolios/{portfolioId}/orders` | Buys (`FILL_OR_KILL` or `IMMEDIATE_OR_CANCEL`) or sells whole shares at the current price (FR-004, FR-010) | 201 |
| `PUT /api/v1/portfolios/{portfolioId}/allocation` | Sets or replaces the whole target allocation; never trades (FR-011) | 200 |
| `GET /api/v1/portfolios/{portfolioId}/rebalance` | Read-only report of what to sell and buy, sells first (FR-007) | 200 |

Errors are RFC 9457 `ProblemDetail` responses:

- **400**: invalid input, e.g. a missing field, a fractional quantity, or an amount of 0 or with more than 2 decimals, which is rejected and never truncated;
- **404**: an unknown id in the path;
- **422**: a broken business rule, e.g. insufficient funds, selling more than held, an unknown ticker, an allocation that does not add up to 100.00 or includes `GOVT`, or a rebalance without an allocation.

A cancelled `FILL_OR_KILL` or a partially filled `IMMEDIATE_OR_CANCEL` is not an error: it returns 201 with its `status`. There is no authentication (NFR-011).

A short session:

```bash
BASE=http://localhost:8080/api/v1
INV=$(curl -s -X POST $BASE/investors -H 'Content-Type: application/json' -d '{"name":"Ana","initialBalance":1000.00}')
ACC=$(echo $INV | jq -r .accountId); PF=$(echo $INV | jq -r .portfolioId)
curl -s $BASE/investors | jq '.investors[0]'

curl -s -X POST $BASE/accounts/$ACC/deposits -H 'Content-Type: application/json' -d '{"amount":250.50}'
curl -s -X POST $BASE/portfolios/$PF/orders -H 'Content-Type: application/json' \
     -d '{"side":"BUY","type":"FILL_OR_KILL","ticker":"AAPL","quantity":2}'
curl -s -X PUT $BASE/portfolios/$PF/allocation -H 'Content-Type: application/json' \
     -d '{"weights":[{"ticker":"AAPL","weight":60.00},{"ticker":"META","weight":40.00}]}'
curl -s $BASE/portfolios/$PF/rebalance
curl -s $BASE/portfolios/$PF
```

More checks per user story are in [`quickstart.md`](./specs/001-portfolio-service-baseline/quickstart.md).

## Business rules in brief

- **Money** is `BigDecimal` with 2 decimals and is never rounded: calculated amounts are truncated (FR-005). Shares are always whole units.
- **`GOVT`** is the debt fund that holds an account's whole uninvested balance. Buys spend it, sells and deposits add to it. It is never part of an allocation or of the rebalance (FR-004, FR-007).
- **Market**: about 100 NASDAQ-100 stocks, each with 100 units shared by all investors (FR-010). A current price is the last close plus a random variation from weighted bands between -90% and +90%. It is simulated with 100–1000 ms of latency (FR-006, NFR-003).
- **Rebalance** (FR-007):
  - target value = invested value × weight;
  - BUY quantities are rounded down, SELL quantities up;
  - no suggestion within ±5 points of the target weight;
  - a price drop vs. the last close above 7%, 13% or 20% turns the suggestion into HOLD (a SELL above 7%; any suggestion above 13%) or REVIEW (above 20%).

## Configuration

Every business threshold and simulation parameter is in [`src/main/resources/application.yaml`](./src/main/resources/application.yaml), never hardcoded (NFR-009). That covers the tolerance band, the price-drop levels, the variation bands, the units per stock, the latencies, the price history ranges, the cache capacity, the random seed and the seeding sizes.

- The keys and defaults are listed in [`INITIAL_REQUIREMENTS.md`, NFR-009](./INITIAL_REQUIREMENTS.md#nfr-009-configuration).
- The validation rules are in [`contracts/configuration.md`](./specs/001-portfolio-service-baseline/contracts/configuration.md).
- An invalid value makes startup fail with a message that names the property:

```bash
./mvnw spring-boot:run -Dspring-boot.run.arguments=--portfolio.rebalance.price-drop-levels.moderate=15.00
```

## Architecture

The code is a single Maven module, packaged by **bounded context** (lightweight DDD). Each context has hexagonal layers: `domain`, `application` (`ports/in`, `ports/out`, `usecases`) and `infrastructure`. The base package is `com.challenge.fintual`.

| Context | Owns |
|---|---|
| `investors` | Investor creation and listing (FR-001, FR-013); orchestrates opening the account and creating the portfolio |
| `accounts` | One account per investor, its single `GOVT` balance, and deposits (FR-002, FR-004, FR-012) |
| `portfoliomanagement` | Portfolios, holdings, buy and sell orders, target allocations and the rebalance (FR-003, FR-004, FR-007, FR-011) |
| `marketdata` | Stock catalog, current prices, last closes, units available and the price history with its LRU cache (FR-006, FR-008–FR-010, NFR-010) |

`entrypoints/api` holds the REST controllers and `entrypoints/jobs` the startup seeder. Both reach a context only through its inbound ports.

### Boundaries

- A context calls another only through that context's inbound ports, from an anti-corruption adapter in its own `infrastructure/acl/`.
- Allowed directions: `investors` → `accounts` and `portfoliomanagement`; `portfoliomanagement` → `accounts` and `marketdata`. There are no cycles.
- ArchUnit enforces these boundaries, the layering and the naming.

### Thread safety

Thread safety for money and units is non-negotiable (NFR-003):

- orders take one `ReentrantLock` per investor account around load, change and save, and fetch the price before taking it;
- Accounts and Market Data each change their own state atomically (`ConcurrentHashMap.compute`);
- locks are always taken in the same order, so deadlocks cannot form.

### Parallelism

Parallelism lives only inside Market Data:

- the per-ticker price calls run as `CompletableFuture`s on virtual threads;
- the price history cache is a `LinkedHashMap` in access order behind one lock, with a future per ticker, so concurrent misses for a ticker load it once.

See the [C4 diagrams](./docs/diagrams/) for the context, container and component views of each context, and the sequence diagrams of a [buy order](./docs/diagrams/mermaid/dynamic-buy-order.md) and a [rebalance](./docs/diagrams/mermaid/dynamic-rebalance.md).

The reasons behind these choices, with the alternatives that were discarded, are in the [Architecture Decision Records](./docs/adr/).

## Tests

```bash
./mvnw test             # unit + ArchUnit tests
./mvnw verify           # everything: unit, ArchUnit, e2e (Cucumber) and the 80% JaCoCo check
./mvnw test -Dtest=ClassName#method   # a single unit test
./mvnw verify -Dit.test=ClassName     # a single *IT test (unit tests still run first)
```

- **Unit**:
  - the domain, in plain JUnit;
  - use cases with mocked outbound ports;
  - `@WebMvcTest` controller slices;
  - the in-memory adapters, including concurrency tests with timeouts, so a deadlock shows up as a failure.
- **ArchUnit**: layering, the boundaries between contexts, naming, and parallelism allowed only in Market Data.
- **E2E**: Cucumber features in `src/test/resources/features/` run against the whole application, with the `e2e` profile (a fixed price history, fixed variations and short latencies).
- **Coverage**: JaCoCo merges unit and e2e coverage, and `./mvnw verify` fails below 80% line coverage. The report is at `target/site/jacoco-merged/index.html`.

## Assumptions and scope

- Data lives only in memory and is lost on restart (NFR-001).
- The price API and the price history store are simulated inside the service, behind outbound ports, so real services can replace them without changing the use cases.
- Out of scope:
  - authentication and authorization (NFR-011);
  - tracing and metrics (NFR-007);
  - withdrawals, closing accounts, deleting investors;
  - deposit idempotency;
  - interest on `GOVT`.
