# Research: Portfolio Management Service Baseline

**Feature**: [spec.md](./spec.md) | **Plan**: [plan.md](./plan.md) | **Date**: 2026-12-26

Phase 0 resolves every open technical point of the plan. Rules that `INITIAL_REQUIREMENTS.md`, `.claude/CLAUDE.md` or `.claude/rules/` already fix are not re-decided here; each entry below covers what they leave open, or a non-obvious consequence of them.

---

## R1. API versioning by path segment (Spring Framework 7 / Boot 4.2)

- **Decision**: Use Spring's built-in API versioning resolved from the path, as `api.md` requires: `spring.mvc.apiversion.use.path-segment: 1` (segments: `api`=0, `v1`=1) and `spring.mvc.apiversion.supported: 1`. Mappings are `/api/{version}/...` with `version = "1"`. The default semantic parser accepts the `v` prefix, so `/api/v1/...` resolves to version `1`.
- **Rationale**: Built-in, no custom resolver. An unsupported version (e.g. `/api/v2/...`) is rejected by the framework with 400.
- **Alternatives considered**: hardcoded `/api/v1/` prefixes (no real versioning, so a breaking change would need duplicated controllers); header or media-type versioning (`api.md` mandates the path).
- **Verify at implementation**: that the `v` prefix is accepted by the default parser and that springdoc 3.3.1 renders the `{version}` segment. If not, configure the parser explicitly (`ApiVersionConfigurer`) in `shared/infrastructure`.

## R2. Price history "external service": file, format and O(1) lookups (NFR-002)

- **Decision**:
  - At startup, `marketdata` generates the history and writes it as **one JSON file**: an object keyed by ticker, each value an array of `{ "date": "YYYY-MM-DD", "close": 123.45 }` in ascending date order. It goes to the path in `market-data.price-history.file`; when that key is empty (the default), a fresh file is created under the system temp directory.
  - When `market-data.price-history.generate: false` (only the `e2e` profile), the configured file is read as is and nothing is generated. That is how `testing.md`'s "test price history JSON with known closes" is provided.
  - The source adapter (`JsonFilePriceHistorySource`) parses the file once, lazily, into an immutable `Map<String, PriceHistory>`. Each read then simulates the configured latency and does an O(1) map lookup. Within a `PriceHistory`, closes are an immutable list in date order, so `lastClose()` is O(1) (last element).
- **Rationale**: the file is the "external store" and the latency is the "network". Re-parsing the whole file on every miss would add I/O cost that NFR-002 does not ask for, and would break the "preferably O(1)" lookup. The cache (NFR-010) still sits in front, so the latency is only paid on a miss.
- **Alternatives considered**: one file per ticker (O(1) by file name, but NFR-002 says "a JSON file"); re-reading the file on every miss (O(file size) per miss); keeping the history only in memory without a file (NFR-002 asks for the file).
- **New configuration keys**: `market-data.price-history.file` and `market-data.price-history.generate` are technical (where the store lives), not business or simulation values, so they do not change NFR-009's business list. They are recorded in [contracts/configuration.md](./contracts/configuration.md).

## R3. History generation (NFR-002, clarified 2026-12-26)

- **Decision**:
  - For each catalog ticker, in catalog order, draw the first close uniformly in cents within `starting-price`. Then, for each following calendar day, apply a daily variation drawn uniformly in hundredths of a percent within `daily-variation-percent`: `close = max(min-close, truncate(previous × (100 + v) / 100))`.
  - The span is one close per calendar day for the 3 months ending the day before startup (spec assumption "History span"), using the injected `Clock`.
- **Rationale**: drawing in whole cents and hundredths keeps everything in `BigDecimal` with no conversion from `double` (FR-005). Catalog order plus a dedicated seeded `Random` makes the history repeatable for a fixed `simulation.random-seed`.
- **Alternatives considered**: `double` arithmetic then rounding (forbidden by FR-005); a geometric random walk with drift (not asked for).

## R4. Current price simulation and band sampling (FR-006, NFR-003)

- **Decision**:
  - `PriceVariationSource` (an outbound port in `marketdata`) returns one variation per call. The simulated adapter first picks an absolute band by its configured probability, then a direction (50/50), then a value uniform in hundredths of a percent inside the band, honouring FR-006's open and closed limits.
    - Down band *k* covers `[-max_k, -max_{k-1})`; the first down band is `[-7.00, 0.00]`.
    - Up band *k* covers `(max_{k-1}, max_k]`.
    - So exactly -20.00 falls in the down 13–20 band (Severe).
  - `current = truncate(lastClose × (100 + v) / 100)`, computed by a pure domain function.
- **Rationale**: discrete hundredths make every band limit testable exactly. Keeping the source behind a port lets `e2e` substitute fixed variations (`testing.md`).
- **Known consequence of FR-005 (not a defect)**: truncating the current price to cents can make the observed drop up to `0.01 / lastClose` × 100 points larger than the drawn variation. With the 1.00 minimum close that can reach 1 point; with typical prices (≥ 50.00) it stays ≤ 0.02 points. The rebalance uses the observed drop (FR-007 step 5), as the source requires. Threshold tests therefore use last closes such as 100.00, where the drop equals the variation exactly.

## R5. Parallel retrieval: where, with what, and how the two latencies combine (NFR-003, NFR-010)

- **Decision**:
  - A single virtual-thread executor (`Executors.newVirtualThreadPerTaskExecutor()`), owned by `marketdata` infrastructure and closed on shutdown, runs one task per ticker for multi-ticker requests.
  - For a current price, each ticker combines two futures: the simulated price-API latency, and the cached history read (`cache.get(ticker)`, a future). It does so with `thenCombine`, so a cold ticker costs about max(history latency, price latency), not their sum.
  - Last close requests run one task per ticker over the cache.
  - The use cases (`GetCurrentPricesUseCase`, `GetLastClosePricesUseCase`) see only a synchronous `Map<String, …>` from their outbound port.
- **Rationale**: each task mostly sleeps, which is the ideal case for virtual threads, as `architecture.md` prescribes. Combining the two waits keeps SC-001 (≤ max latency + 20% for up to 10 tickers) true even on a cold cache, and SC-002 (cold rebalance ≤ 2.5 s).
- **Alternatives considered**:
  - A fixed platform pool: it caps parallelism at the pool size, and 100 tickers would queue.
  - Parallel streams: they run on the common ForkJoinPool, which blocking sleeps starve.
  - Structured concurrency (`StructuredTaskScope`): still a preview API in Java 25, so it needs `--enable-preview`.
  - Sequential history then price latency: up to 2 s cold, which breaks SC-001.
- **Randomness and threads**: variations are drawn from a seeded `java.util.Random`, which is thread-safe. With concurrent tasks the order of draws across tickers is not repeatable even with a fixed seed. The seed guarantees repeatable history (R3) and seeding (R11); `e2e` fixes variations through the port (R13).
- **ArchUnit**: `CompletableFuture`, `ExecutorService` and `Executors` are allowed only in `marketdata.infrastructure` (production classes only), per `testing.md`.

## R6. LRU price-history cache (NFR-010)

- **Decision**:
  - `LruPriceHistoryCache` holds a `LinkedHashMap<String, CompletableFuture<PriceHistory>>(16, 0.75f, true)` that overrides `removeEldestEntry(size() > capacity)`. Every map operation, `get` included, is guarded by one `ReentrantLock`.
  - `get(ticker)`:
    1. Under the lock, return the existing future if there is one; otherwise create one, put it, and become its owner.
    2. Outside the lock, the owner loads the history through the source and completes the future.
    3. On failure, the owner calls `map.remove(ticker, thatFuture)` under the lock (only if the entry is still the same future) and completes the future exceptionally, so the next caller retries.
  - A ticker with no history loads successfully as an empty `PriceHistory`, and that result is cached.
- **Rationale**: this follows NFR-010 and `architecture.md` literally: exclusive lock (not read-write, since reads reorder), short critical sections, one shared load per ticker, failures never cached.
- **Edge**: an in-flight future evicted at capacity still completes for its current waiters; a later request for that ticker loads again. This is acceptable and only matters with a capacity smaller than the concurrent working set.
- **Alternatives considered**: `ConcurrentHashMap.computeIfAbsent` with the slow load inside it (blocks other keys' bins and has no LRU); `Collections.synchronizedMap` (the load would run under the lock); a read-write lock (invalid, since `get` reorders).

## R7. Thread safety of money, holdings and units (NFR-003, constitution IV)

- **Decision**: apply `architecture.md` "Thread safety" exactly. The concrete mechanisms:
  - **Stored entities are never mutated in place.** In-memory repositories hold entities in a `ConcurrentHashMap`. They return a copy on load, and `save` stores a copy. Readers (portfolio view, rebalance) therefore always see a complete, consistent snapshot, which covers the spec edge case "allocation replaced during a rebalance".
  - **Accounts**: `InMemoryAccountRepository.update(accountId, change)` runs the domain change inside `ConcurrentHashMap.compute`, which is atomic per key and is Accounts' "short internal lock". Deposits use it without the order lock.
  - **Market Data units**: `InMemoryStockAvailabilityRepository.update(ticker, change)` works the same way, through `compute`.
  - **Portfolio Management**: `AccountLocks` (outbound port) is implemented by `ReentrantLockAccountLocks`, a `ConcurrentHashMap<UUID, ReentrantLock>` filled with `computeIfAbsent`. Buy, sell, set-allocation, seed-holdings and the portfolio view run under the investor's account lock. Prices are fetched **before** taking it.
  - **Lock order**: account lock, then (Accounts or Market Data) `compute`. `compute` lambdas never call another context or map, so no cycle and no deadlock.
- **Buy sequence under the lock** (FR-004, clarified 2026-12-26):
  1. Read available units.
  2. Compute the fillable quantity: for FILL_OR_KILL, the requested quantity if available ≥ requested, otherwise 0; for IMMEDIATE_OR_CANCEL, `min(requested, available)`.
  3. If the fillable quantity is 0, the order is CANCELLED.
  4. Check the balance against `fillable × price`; if insufficient, reject (422).
  5. Reserve the units: all-or-nothing for FILL_OR_KILL, up to the fillable quantity for IMMEDIATE_OR_CANCEL. If 0 units are reserved, the order is CANCELLED.
  6. Decrease the balance by `reserved × price`. This cannot fail: the account lock excludes other buys, and deposits only add.
  7. Add the holding and save the portfolio.
  - Status: FILLED if reserved = requested; PARTIALLY_FILLED otherwise.
- **Sell sequence under the lock**: `portfolio.removeStocks` (rejects selling more than held), save, increase the balance by `truncate(quantity × price)`, return the units (cannot fail: returned units never exceed what was reserved).
- **Rationale**: the minimum locking that makes every money and units path linearizable, with the price latency outside every lock.
- **Alternatives considered**: a global lock (serializes all investors); optimistic versioning with retries (more code, no benefit in memory); locks inside entities (forbidden by `domain.md`).

## R8. Rebalance calculation details (FR-007, clarified 2026-12-26)

- **Decision** (a pure domain service, `RebalanceCalculator`; all intermediate divisions use `Amounts.divide` with 10 decimals):
  - **Prices**: the use case requests current prices once and last closes once for `held ∪ allocation`, and passes those maps in. Each ticker's price is therefore the same in every step (FR-007, clarified). The current-price call warms the cache, so the last-close call is a hit.
  - **Values and differences**:
    - `currentValue = qty × price` (exact, 2 decimals).
    - `invested = Σ currentValue`. If it is 0, the report is empty with an invested value of 0.00.
    - `currentWeight = currentValue × 100 / invested`.
    - `targetValue = invested × weight / 100`.
    - `diff = targetValue − currentValue`.
  - **Tolerance**: for allocation tickers, skip when `|currentWeight − targetWeight| ≤ tolerance-band`. It does not apply to held tickers absent from the allocation.
  - **Quantities**: BUY is `wholeSharesDown(diff / price)`; SELL is `wholeSharesUp(|diff| / price)`. A SELL can never exceed the quantity held, since `|diff| ≤ currentValue`. Quantity 0 is omitted.
  - **Drop and level**:
    - `drop = truncate((lastClose − price) × 100 / lastClose)`; a negative drop counts as 0. Every ticker has a last close (FR-006, NFR-002); a missing one is a precondition violation (`IllegalArgumentException`), never reached because the current-price call fails first with 422.
    - Levels, with thresholds as "greater than": `> extreme` gives REVIEW; `> severe` gives HOLD; `> moderate` turns a SELL into HOLD and keeps a BUY.
  - **Amount**: `truncate(qty × price)`; HOLD and REVIEW have quantity 0 and amount 0.00.
  - **Order**: SELL, then BUY, then HOLD, then REVIEW; ties by ticker, so the output is deterministic. The source only requires "sells first".
- **Rationale**: a direct transcription of the steps, with deterministic output for tests.

## R9. Errors and HTTP mapping (`api.md`)

- **Decision**:
  - Top-level `shared/domain/exceptions/`:
    - `DomainException` (abstract, unchecked), mapped to **422**.
    - `NotFoundException` (unchecked, **not** a `DomainException`), mapped to **404**. It is thrown only for path ids (investor, account, portfolio); each context subclasses it (e.g. `PortfolioNotFoundException`).
  - `InvalidRequestException` lives in `entrypoints/api` (entrypoint-only), mapped to **400**. Malformed JSON, a missing body and an unsupported API version also map to 400.
  - Anything else maps to 500 with a generic `ProblemDetail`, never a stack trace.
  - 409 is reserved; no duplicate or conflict case exists in this baseline, because creation never collides (UUIDs) and concurrency is serialized, not rejected.
- **Rationale**: `api.md` maps 404 to unknown path ids only, and 422 to every `DomainException`. Keeping "not found" outside `DomainException` stops the advice from having to rely on handler specificity.
- **Input precision** (FR-012, FR-001): trailing zeros do not count as decimals, so a received amount (deposit or initial balance) is accepted when `stripTrailingZeros().scale() ≤ 2`. `10.50` and `10.500` are accepted, and `10.555` is rejected (400, never truncated). Accepted amounts are then normalized to scale 2 with `Amounts.normalize` (1000 → 1000.00, 10.500 → 10.50), so every amount stored and returned has exactly 2 decimals (SC-005). Weights follow the same decimals rule, checked in the domain (422).

## R10. Configuration binding and validation (NFR-009)

- **Decision**:
  - Configuration is bound to `@ConfigurationProperties` **records** validated in their compact constructors. A violation throws `IllegalArgumentException`, binding fails and the application does not start.
  - Each context binds its own prefix in `<context>/infrastructure/config` (`PortfolioProperties`, `MarketDataProperties`).
  - `simulation.random-seed` is bound in top-level `shared/infrastructure/config` (`SimulationProperties`). It hands each consumer its own `Random`: seeded with `seed` mixed with a fixed per-purpose salt when a seed is set, unseeded otherwise. History, variations and seeding therefore draw from independent streams.
  - `seeding.*` is bound in `entrypoints/jobs` (`SeedingProperties`, per `architecture.md`).
  - Cross-context rule ("seeding that could need more units of a stock than are available"): `investors × units-per-holding.max > max-units-per-stock` makes startup fail. The seeder checks it before creating anything, reading the maximum through Market Data's `GetStockAvailabilityPort`. An exception in an `ApplicationRunner` aborts `SpringApplication.run`.
- **Rationale**: no new dependency (no `spring-boot-starter-validation`). The cross-field rules (ascending levels, probabilities adding up to 100, starting price ≥ minimum close) need custom code anyway. Input validation of requests is by hand per `api.md`.
- **Alternatives considered**: Jakarta Bean Validation (`@Validated`), which is a new dependency and still needs custom validators for cross-field rules.

## R11. Startup data seeding (NFR-008)

- **Decision**: `StartupDataSeeder` (an `ApplicationRunner` in `entrypoints/jobs`) uses its own seeded `Random` and only inbound ports:
  1. Validate the units feasibility (R10).
  2. Read the catalog (sorted tickers) through `ListStocksPort`.
  3. For each investor *i* (1..N):
     - name `Seeded investor i`;
     - balance uniform in cents within `initial-balance`;
     - *k* holdings, *k* uniform in `holdings-per-investor`;
     - *k* distinct tickers drawn from the catalog, with units each uniform in `units-per-holding`;
     - one more catalog ticker not held.
  4. Call `CreateInvestorPort`, then `SeedHoldingsPort` (assigns holdings and reserves units FILL_OR_KILL-style, with no price and no balance change), then `SetAllocationPort`. Weights: `w = truncate(100 / (k+1))` for each ticker, and the last one gets `100 − w × k`.
  - A failed reservation, impossible after step 1, aborts startup.
  - SC-007 compares tickers, quantities, balances and allocations across restarts; ids are random UUIDs and are excluded.
- **Rationale**: it reuses the same ports as the API (spec US5 scenario 5) and matches `architecture.md`'s seeding design.

## R12. Logging (NFR-007)

- **Decision**:
  - SLF4J loggers in **use cases** and adapters, never in `domain` (pure JDK). SLF4J is not Spring, so the application-layer ArchUnit rule allows it.
  - Logged at INFO:
    - each order, with its id, portfolio id, ticker, requested and executed quantity, price and status;
    - each deposit, with its id, account id and amount;
    - each rejection, with its ids, ticker and quantity or amount, and reason.
  - Cache misses, evictions and the startup summary are logged at DEBUG/INFO. Full requests are never logged.

## R13. Test strategy specifics (NFR-006, `testing.md`)

- **Decision**:
  - **Unit tests**:
    - domain entities and `RebalanceCalculator`, with every FR-007 edge case and the thresholds at exactly 5, 7, 13 and 20;
    - band sampling (fixed seed, 10,000 samples, ±2 points; SC-008);
    - history generation, minimum close and LRU cache (hit, miss, eviction at capacity + 1, access refresh, concurrent single load, failed load retried);
    - concurrency tests with `ExecutorService` and a timeout per test, so a deadlock fails.
  - **Slices**: controllers with `@WebMvcTest`.
  - **Architecture**: ArchUnit rules as listed in `testing.md`.
  - **E2E**: Cucumber `.feature` files per context against `RANDOM_PORT`, with the `e2e` profile:
    - fixed seed and short latencies;
    - `price-history.generate: false` with a test JSON holding known closes for **every** catalog ticker;
    - a test `@Primary` `PriceVariationSource` whose variations are set in Given steps.
  - Market Data has no REST endpoint (none is defined in `api.md`), so its e2e steps call its inbound ports from the Spring context the running app uses. Every other story is driven over HTTP.
  - Startup failures on invalid configuration are tested with `ApplicationContextRunner`/`SpringApplication` runs per invalid value.
- **Rationale**: it covers each mandatory case of `testing.md` and keeps randomness out of e2e assertions.

## R14. Ticker without price history in the running service

- **Finding**: generated histories cover every catalog ticker, so in the running service every Stock has a last close and a current price. The FR-007 edge case "ticker without closing price history → Normal" can only occur when another source feeds the prices (a future real API) or a fixed history file omits a ticker.
- **Decision**:
  - Last Close Price omits tickers without history (FR-009).
  - The simulated Current Price adapter rejects a ticker without history with `PriceUnavailableException` (a `DomainException`, 422; FR-006).
  - `RebalanceCalculator` requires a last close for every ticker; a missing one is a precondition violation (`IllegalArgumentException`).
  - The `e2e` history file includes every catalog ticker, so this path is never hit end to end.
- **Status**: added to FR-006 and FR-007 on 2026-12-26 at the user's request (the FR-007 "treated as Normal" edge case was replaced by a note that it cannot happen).

## R15. Documentation (NFR-005) and README

- **Decision**:
  - Mermaid C4 under `docs/diagrams/`:
    - `c4-1-context.md`: investor, service, simulated external price API and history store;
    - `c4-2-container.md`: the single Spring Boot container, the in-memory stores and the JSON file;
    - `c4-3-components-<context>.md`: one per bounded context, showing ports, use cases and adapters;
    - `dynamic-buy-order.md` and `dynamic-rebalance.md`: sequence diagrams for the lock order and the parallel price calls.
  - README: how to run, the endpoints, and the two deliberate deviations from the challenge wording (holdings by ticker; rebalance as a domain service), as constitution Principle I requires.
