---
paths:
  - "src/main/java/**"
  - "src/test/java/**/architecture/**"
---

# Architecture

Every bounded context (`investors`, `accounts`, `portfoliomanagement`, `marketdata` and any new one, all at the same level under `com.challenge.fintual`) follows this template:

```
<context>/
├── domain/               entities and domain services (see domain.md)
├── application/
│   ├── ports/in/         BuyStocksPort: one interface per use case, plus its input/output records
│   ├── ports/out/        PortfolioRepository, CurrentPriceProvider, RebalanceSettings
│   └── usecases/         BuyStocksUseCase: annotated @UseCase, implements BuyStocksPort
├── infrastructure/
│   ├── persistence/      InMemoryPortfolioRepository
│   ├── acl/              MarketDataCurrentPriceProvider: calls another context's ports/in
│   └── config/           @ConfigurationProperties records and the settings adapters
└── shared/               used by several layers of this context only (non-domain exceptions, constants)
```

## Dependencies

- `domain` depends only on the JDK and top-level `shared/domain`.
- `application` depends only on its own `domain` and top-level `shared/domain`, never on `infrastructure`, `entrypoints` or Spring.
- `infrastructure` implements `ports/out`, and may use Spring.
- Inbound ports take and return records defined in `ports/in`, never domain entities.
- `entrypoints/api` and `entrypoints/jobs` reach a context only through its `ports/in` interfaces (constructor injection), never through use cases, the domain or infrastructure.
- Startup data seeding (NFR-008) is a runner in `entrypoints/jobs` (e.g. `StartupDataSeeder`, an `ApplicationRunner`) that calls only inbound ports: create investor (FR-001), set allocation (FR-011), and a seeding-only port in `portfoliomanagement` (e.g. `SeedHoldingsPort` / `SeedHoldingsUseCase` / `SeedHoldingsCommand`). That port assigns holdings directly and reserves their units in Market Data (FR-010), without fetching prices or decreasing the balance. Its settings are bound in `entrypoints/jobs` like any other configuration record.

## Between contexts

- A context calls another only through that context's `ports/in`, from an adapter in its own `infrastructure/acl/` that implements one of its `ports/out`.
- It never imports another context's `domain`, `usecases`, `ports/out` or `infrastructure`. Domain services stay internal to their context.
- `portfoliomanagement` refers to stocks only by ticker and never holds Market Data objects.
- Contexts depend on each other without cycles: `investors` → `accounts`, `portfoliomanagement`; `portfoliomanagement` → `accounts`, `marketdata`. Creating an investor is orchestrated by `investors`: it creates the account, then the portfolio. `accounts` never calls another context.
- Prices are always requested in batch through Current Price (FR-006) or Last Close Price (FR-009). Both read the last closing price through the same price history cache (NFR-010), so the history latency is only paid on a cache miss; they stay separate because they return different data.

## Naming

- Inbound port `<Action>Port`, implemented by `<Action>UseCase`.
- Inputs: `<Action>Command` records for state changes, `<Action>Query` records for reads. A query never changes state.
- Outbound ports are named by role (`PortfolioRepository`, `CurrentPriceProvider`). Adapters are prefixed with their technology or source (`InMemoryPortfolioRepository`, `MarketDataCurrentPriceProvider`).
- Outbound ports hide where data comes from, so an in-memory or simulated adapter (e.g. the simulated prices) can later be swapped for a real external API without touching the use cases.

## Shared

- A context's `shared`: used by several layers of that context only.
- Top-level `shared`: needed by several contexts, kept small. `shared/domain` is pure Java (`@UseCase`, money helpers); `shared/infrastructure` holds Spring-side pieces.

## Configuration (NFR-009)

- `application.yaml` values are bound in `infrastructure/config` to validated `@ConfigurationProperties` records, so invalid values fail at startup.
- Use cases read them only through a settings port in `ports/out` (e.g. `RebalanceSettings`), implemented in `infrastructure/config`. The domain receives plain values as arguments.

## Thread safety

- The domain has no locks (domain.md). Thread safety lives in the use cases and in each context that owns shared state.
- An order use case in `portfoliomanagement` locks only the investor's account, around load, change and save, through an outbound port (e.g. `AccountLocks`) implemented by a keyed `ReentrantLock` map in its infrastructure. It fetches prices before taking the lock, so the price latency is never paid while holding it.
- Each context changes its own shared state atomically inside the context: Market Data reserves and returns units (e.g. `reserveUnits(ticker, quantity, FILL_OR_KILL | IMMEDIATE_OR_CANCEL)`), and Accounts applies its own balance decreases and increases (e.g. `decreaseBalance(accountId, amount)`, `increaseBalance(accountId, amount)`). An account has only a balance.
- Locks are always taken in the same order: the account lock first, then the short internal lock of Accounts or Market Data, which never calls another context. No cycle can form, so deadlocks are not possible.
- Inside the account lock, a buy checks funds, then reserves units, then decreases the balance; once the reservation succeeds, the balance decrease cannot fail. A sell reduces the holding (removing it only when it reaches 0), then increases the `GOVT` balance, then returns the units; returning units cannot fail. `SeedHoldingsUseCase` takes the same account lock, because it changes holdings.
- A deposit (FR-012) lives entirely in `accounts` (`DepositPort`, `DepositUseCase`, `DepositCommand`) and calls no other context. It uses `increaseBalance` atomically inside Accounts and does not take the order account lock: it only adds money, so it can never leave a buy in progress without funds.

## Parallel execution

- Parallel execution (`CompletableFuture`, executors) lives only inside a context that wraps a slow external service, behind that context's own infrastructure adapter, never in the contexts that consume it.
- With the current scope that is only `marketdata`: its price lookups simulate an external API with 100 to 1000 ms of latency (NFR-002, NFR-003). `investors`, `accounts` and `portfoliomanagement` work in memory with no latency and must not parallelize anything; it would add complexity with no gain.
- Parallel calls use `CompletableFuture` on a virtual-thread executor (`Executors.newVirtualThreadPerTaskExecutor()`), since each task mostly waits on a simulated latency (NFR-003).
- The price history cache (NFR-010) guards only its map operations with its lock; a miss loads outside the lock through a per-ticker future, so misses for different tickers load in parallel and misses for the same ticker share one load. If a load fails, its future is removed from the map so the next request retries it; a failed load is never cached.
- A future context that wraps another slow external service (e.g. a real broker that executes orders, a notification service for the bulk job, an external price for `GOVT`) handles its own parallelism the same way inside its adapter, and its consumers stay sequential.
- This section is only about parallel execution. Every context that handles money still needs thread safety (see Thread safety).
