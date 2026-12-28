# Quickstart: Validate the Portfolio Management Service Baseline

**Feature**: [spec.md](./spec.md) | **Plan**: [plan.md](./plan.md) | **API contract**: [contracts/openapi.yaml](./contracts/openapi.yaml)

A run-and-check guide: it proves each user story works end to end. Request and response shapes are in the API contract; rules are in `INITIAL_REQUIREMENTS.md`.

## Prerequisites

- JDK 25 (or Docker), from the repository root.
- `curl` and `jq` for the manual checks.

## 1. Automated validation (the gate)

```bash
./mvnw test      # unit + ArchUnit (fast)
./mvnw verify    # + Cucumber e2e (e2e profile) + JaCoCo ≥ 80% merged line coverage
```

Expected: build success; the JaCoCo check passes; the report is at `target/site/jacoco-merged/index.html`. E2E features run per context from `src/test/resources/features/<context>/`.

## 2. Run the service

```bash
./mvnw spring-boot:run
# or
docker build -t fintual-portfolio-srv . && docker run --rm -p 8080:8080 fintual-portfolio-srv
```

Expected at startup (logs):
- the price history is generated for every NASDAQ-100 ticker (US1);
- 10 seeded investors are created with holdings and allocations (US5);
- the custom stereotype beans list shows every `*UseCase`.

Swagger UI: <http://localhost:8080/swagger-ui.html>.

For repeatable data, set a seed: `./mvnw spring-boot:run -Dspring-boot.run.arguments=--simulation.random-seed=42`.

## 3. Manual checks per story

```bash
BASE=http://localhost:8080/api/v1
```

### US2: investor, portfolio view, deposits

```bash
INV=$(curl -s -X POST $BASE/investors -H 'Content-Type: application/json' \
      -d '{"name":"Ana","initialBalance":1000.00}')
ACC=$(echo $INV | jq -r .accountId); PF=$(echo $INV | jq -r .portfolioId)

curl -s $BASE/portfolios/$PF | jq                    # holdings [], govtBalance 1000.00
curl -s -X POST $BASE/accounts/$ACC/deposits -H 'Content-Type: application/json' \
     -d '{"amount":250.50}' | jq                     # 201, balance 1250.50
curl -s -o /dev/null -w '%{http_code}\n' -X POST $BASE/accounts/$ACC/deposits \
     -H 'Content-Type: application/json' -d '{"amount":10.005}'   # 400
```

### US3: buy and sell

```bash
curl -s -X POST $BASE/portfolios/$PF/orders -H 'Content-Type: application/json' \
     -d '{"side":"BUY","type":"FILL_OR_KILL","ticker":"AAPL","quantity":2}' | jq   # 201 FILLED (or 422 if funds are short at this price)
curl -s $BASE/portfolios/$PF | jq                    # AAPL 2, govtBalance reduced by the order amount
curl -s -X POST $BASE/portfolios/$PF/orders -H 'Content-Type: application/json' \
     -d '{"side":"SELL","ticker":"AAPL","quantity":3}' | jq                        # 422 (more than held)
```

Checking FILL_OR_KILL versus IMMEDIATE_OR_CANCEL against scarce units, and concurrency, is left to the e2e and unit suites: they need controlled units and prices.

### US4: allocation and rebalance

```bash
curl -s -o /dev/null -w '%{http_code}\n' $BASE/portfolios/$PF/rebalance          # 422 (no allocation yet)
curl -s -X PUT $BASE/portfolios/$PF/allocation -H 'Content-Type: application/json' \
     -d '{"weights":[{"ticker":"AAPL","weight":60.00},{"ticker":"META","weight":40.00}]}' | jq   # 200
curl -s -o /dev/null -w '%{http_code}\n' -X PUT $BASE/portfolios/$PF/allocation \
     -H 'Content-Type: application/json' \
     -d '{"weights":[{"ticker":"AAPL","weight":60.00},{"ticker":"GOVT","weight":40.00}]}'        # 422
curl -s $BASE/portfolios/$PF/rebalance | jq          # investedValue, suggestions (SELL first)
curl -s $BASE/portfolios/$PF | jq                    # unchanged by the rebalance
```

The exact figures depend on random current prices. The hand-checked cases (spec US4 scenarios 4–11) run in e2e with fixed variations and in `RebalanceCalculatorTest`.

### US5: seeding

With `--simulation.random-seed=42`, restart twice and compare the seeding summary logged at startup: the same tickers, quantities, balances and allocations each time (ids differ).

### US1: Market Data

There is no REST endpoint (none is defined in `api.md`). Validate it through:
- `./mvnw verify`: the `features/marketdata/` scenarios call the Market Data inbound ports inside the running app;
- the unit tests of the LRU cache, the band sampling, the history generation and the units reservation.

## 4. Startup failure on invalid configuration (NFR-009)

```bash
./mvnw spring-boot:run -Dspring-boot.run.arguments=--portfolio.rebalance.price-drop-levels.moderate=15.00
```

Expected: startup fails with a binding error naming the property (here, the levels are not ascending). Each rule in [contracts/configuration.md](./contracts/configuration.md) has an automated test.
