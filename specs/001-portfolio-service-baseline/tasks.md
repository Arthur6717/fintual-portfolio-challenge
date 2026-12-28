---

description: "Task list for the Portfolio Management Service Baseline"
---

# Tasks: Portfolio Management Service Baseline

**Input**: Design documents from `specs/001-portfolio-service-baseline/`

**Prerequisites**: [plan.md](./plan.md), [spec.md](./spec.md), [research.md](./research.md), [data-model.md](./data-model.md), [contracts/](./contracts/), [quickstart.md](./quickstart.md)

**Tests**: REQUIRED. NFR-006 and constitution Principle VI mandate unit, ArchUnit and e2e tests with ≥ 80% coverage, and `.claude/rules/testing.md` lists mandatory cases. Within each story, write the tests first and make sure they fail before implementing.

**Organization**: tasks are grouped by user story (spec priorities P1–P5) so each story can be implemented and tested as an increment.

**Binding rules for every task** (not repeated per task):
- `.claude/CLAUDE.md`, and in `.claude/rules/`: `architecture.md`, `domain.md`, `api.md`, `testing.md`.
- Constitution Principles I–VI.
- Javadoc on every use case, domain service and rule cites its FR/NFR IDs.
- Constructor injection only.
- English only.
- Test methods are named `should<Outcome>When<Condition>()`.

## Format: `[ID] [P?] [Story] Description`

- **[P]**: can run in parallel (different files, no dependency on an incomplete task)
- **[Story]**: the user story the task belongs to (US1–US5)

## Path Conventions

- Production code: `src/main/java/com/challenge/fintual/<context>/<layer>/...`
- Tests: `src/test/java/com/challenge/fintual/...`, mirroring the production package
- Resources: `src/main/resources/`, `src/test/resources/`
- Field constraints are cited as `data-model.md › Entity.field`, the canonical definition.

---

## Phase 1: Setup (Shared Infrastructure)

**Purpose**: project skeleton, configuration file and e2e harness.

- [X] T001 Create the package skeleton from plan.md "Source Code": `domain/`, `application/ports/in/`, `application/ports/out/`, `application/usecases/` and `infrastructure/` for each context, plus `entrypoints/api/<context>/dto/` and `entrypoints/jobs/config/`. Root: `src/main/java/com/challenge/fintual/`. Delete each `.gitkeep` once its folder has a real file.
- [X] T002 Write every key in `src/main/resources/application.yaml`: the NFR-009 defaults from `INITIAL_REQUIREMENTS.md`, `market-data.price-history.file` (empty) and `generate: true` (research R2), and `spring.mvc.apiversion.use.path-segment: 1` and `supported: 1` (research R1). Keep `server.port` and `spring.application.name`. See contracts/configuration.md.
- [X] T003 [P] Create the stock catalog in `src/main/resources/marketdata/nasdaq-100.txt`: the current NASDAQ-100 constituents, one ticker per line, sorted, no `GOVT` (FR-008; spec assumption "NASDAQ-100 catalog").
- [X] T004 [P] Create the `e2e` profile in `src/test/resources/application-e2e.yaml`: fixed `simulation.random-seed: 42`, latencies `{min: 0, max: 5}`, `market-data.price-history.generate: false` and `file: classpath:marketdata/price-history-e2e.json` (contracts/configuration.md, "`e2e` profile").
- [X] T005 [P] Create the Cucumber harness:
  - `src/test/java/com/challenge/fintual/e2e/CucumberIT.java`: a `@Suite` with `@IncludeEngines("cucumber")`, `@SelectClasspathResource("features")`, and the glue set to `com.challenge.fintual.e2e`.
  - `src/test/java/com/challenge/fintual/e2e/CucumberSpringConfiguration.java`: `@CucumberContextConfiguration`, `@SpringBootTest(webEnvironment = RANDOM_PORT)`, `@ActiveProfiles("e2e")`.
  - `src/test/java/com/challenge/fintual/e2e/ApiClient.java`: a shared HTTP helper bound to the random port, used by the step definitions.
- [X] T006 Create the test price history in `src/test/resources/marketdata/price-history-e2e.json`. It needs known closes for every ticker in T003, in the research R2 format (ticker → `[{date, close}]`). The default is 3 days per ticker with a last close of 100.00; list in a top comment of the steps file (T031) any ticker given different closes. Depends on T003.

---

## Phase 2: Foundational (Blocking Prerequisites)

**Purpose**: shared kernel, error mapping, configuration plumbing and architecture rules that every story needs.

**⚠️ CRITICAL**: no user story work can begin until this phase is complete.

- [X] T007 [P] Write `src/test/java/com/challenge/fintual/shared/domain/AmountsTest.java`. Cover:
  - truncation, never rounding (e.g. 1.999 → 1.99, -1.999 → -1.99);
  - `divide` keeping 10 decimals DOWN (100 / 3), and throwing on a zero divisor;
  - `wholeSharesDown` and `wholeSharesUp` at exact integers and just above them;
  - `hasAtMostTwoDecimals` (10.50 and 10.500 true, 10.555 false), per research R9;
  - `normalize(1000)` → 1000.00 and `normalize(10.500)` → 10.50 (SC-005).
- [X] T008 [P] Implement `src/main/java/com/challenge/fintual/shared/domain/Amounts.java`, including `normalize` (data-model.md › "Top-level shared/domain"; FR-005; `domain.md`). Depends on nothing; T007 must fail first.
- [X] T009 [P] Create `src/main/java/com/challenge/fintual/shared/domain/Tickers.java` with the `GOVT` constant (FR-004, FR-007).
- [X] T010 [P] Create `src/main/java/com/challenge/fintual/shared/domain/exceptions/DomainException.java` (abstract, unchecked) and `NotFoundException.java` (unchecked, **not** a `DomainException`), per research R9.
- [X] T011 [P] Implement `src/main/java/com/challenge/fintual/shared/infrastructure/config/SimulationProperties.java`: a `@ConfigurationProperties("simulation")` record with a nullable `randomSeed`, and `randomFor(String purpose)`, which returns an independent `java.util.Random` per purpose (seeded when the seed is set, unseeded otherwise) (research R10). Test it in `src/test/java/com/challenge/fintual/shared/infrastructure/config/SimulationPropertiesTest.java`: the same seed and purpose give the same sequence; different purposes give different sequences.
- [X] T012 [P] Create `src/main/java/com/challenge/fintual/shared/infrastructure/config/ClockConfig.java`, exposing a `java.time.Clock` bean (`Clock.systemUTC()`) for deposit timestamps and the history span.
- [X] T013 Add `@ConfigurationPropertiesScan` to `src/main/java/com/challenge/fintual/FintualApplicationStarter.java`. Keep the existing `@ComponentScan` filters unchanged (`.claude/CLAUDE.md`, "Custom stereotypes").
- [X] T014 [P] Write `src/test/java/com/challenge/fintual/entrypoints/api/RequestChecksTest.java`. Cover:
  - required fields;
  - positive whole quantities;
  - known enum values;
  - amounts > 0 (deposits) and ≥ 0 (initial balance), with at most 2 decimals and never truncated (research R9).
- [X] T015 [P] Implement `src/main/java/com/challenge/fintual/entrypoints/api/InvalidRequestException.java` and `src/main/java/com/challenge/fintual/entrypoints/api/RequestChecks.java`, the hand-written input checks from `api.md` that throw `InvalidRequestException`. T014 must fail first.
- [X] T016 Implement `src/main/java/com/challenge/fintual/entrypoints/api/ApiExceptionHandler.java`, a `@RestControllerAdvice` returning `ProblemDetail`:
  - `InvalidRequestException`, unreadable JSON, a missing body and an unsupported API version → 400;
  - `NotFoundException` → 404;
  - `DomainException` → 422;
  - anything else → 500, with no stack trace (research R9).
  - Test it in `src/test/java/com/challenge/fintual/entrypoints/api/ApiExceptionHandlerTest.java` with `@WebMvcTest` and a test-only controller that throws each kind.
- [X] T017 Verify API versioning: a `@WebMvcTest` in `src/test/java/com/challenge/fintual/entrypoints/api/ApiVersioningTest.java`, using a test controller mapped `/api/{version}/ping` with `version = "1"`, checks that `/api/v1/ping` resolves and `/api/v2/ping` returns 400. Add `src/main/java/com/challenge/fintual/shared/infrastructure/web/ApiVersioningConfig.java` only if the `v` prefix is not accepted by default (research R1).
- [X] T018 [P] Write `src/test/java/com/challenge/fintual/architecture/ArchitectureTest.java` with every rule in `testing.md` "ArchUnit". Every rule imports production classes only (`ImportOption.DoNotIncludeTests`):
  - no Spring or infrastructure in `domain`;
  - no infrastructure, entrypoints or Spring in `application` (SLF4J allowed, research R12);
  - entrypoints depend only on `ports/in`;
  - no imports of another context's `domain`, `usecases`, `ports/out` or `infrastructure`;
  - `@UseCase` classes live in `usecases` and end in `UseCase`;
  - controllers are named `<Resource><Method>Controller`;
  - `CompletableFuture`, `ExecutorService` and `Executors` appear only in `marketdata..infrastructure..`;
  - contexts are free of cycles.

**Checkpoint**: `./mvnw test` passes; the foundation is ready.

---

## Phase 3: User Story 1 — Market Data: catalog, prices and availability (Priority: P1) 🎯 MVP

**Goal**: a shared market simulation that offers the stock catalog, multi-ticker current and last-close prices (parallel, cached history) and atomic unit reservation (FR-006, FR-008, FR-009, FR-010, NFR-002, NFR-003, NFR-010).

**Independent Test**: with no investor, account or portfolio, call the Market Data inbound ports inside the running app (`features/marketdata`) and run the unit suites. Spec US1 scenarios 1–12 pass.

### Tests for User Story 1 ⚠️ (write first, must fail)

- [X] T019 [P] [US1] `src/test/java/com/challenge/fintual/marketdata/domain/StockAvailabilityTest.java`. Cover:
  - `reserveAllOrNothing` (enough units, short of units);
  - `reserveUpTo` (partial, 0 available);
  - `release` up to `maxUnits`;
  - `release` beyond `maxUnits` throws.
- [X] T020 [P] [US1] `src/test/java/com/challenge/fintual/marketdata/domain/PriceHistoryTest.java` and `CurrentPriceTest.java`. Cover:
  - `lastClose()` returns the last entry, and `Optional.empty()` for an empty history;
  - current price = truncated last close × (100 + v) / 100, at v = -90.00, -20.00, 0.00 and +90.00 with a last close of 100.00, and staying positive with the minimum close of 1.00.
- [X] T021 [P] [US1] `src/test/java/com/challenge/fintual/marketdata/infrastructure/pricing/RandomPriceVariationSourceTest.java`, with a fixed seed. Cover:
  - the open and closed band limits of research R4 (exactly -20.00 falls in the down 13–20 band; 0.00 only in the first down band);
  - over 10,000 samples, each band's frequency is within ±2 points of its probability (SC-008);
  - no value beyond ±90.00.
- [X] T022 [P] [US1] `src/test/java/com/challenge/fintual/marketdata/infrastructure/pricing/PriceHistoryGeneratorTest.java`. Cover:
  - one close per calendar day for 3 months ending the day before a fixed `Clock`;
  - the first close lies within `starting-price`;
  - consecutive closes stay within `daily-variation-percent`, and none falls below `min-close` (force it with a low starting price);
  - the same seed gives an identical history;
  - the JSON written matches the research R2 format.
- [X] T023 [P] [US1] `src/test/java/com/challenge/fintual/marketdata/infrastructure/pricing/LruPriceHistoryCacheTest.java`. Cover:
  - hit, miss, and eviction at capacity + 1 (exactly one ticker evicted);
  - access order refreshed by a read;
  - 50 concurrent `get`s of one uncached ticker cause exactly one load (SC-003);
  - different tickers load in parallel;
  - a failed load is not cached and the next call retries it;
  - every concurrent test has a timeout (NFR-010; `testing.md`).
- [X] T024 [P] [US1] `src/test/java/com/challenge/fintual/marketdata/infrastructure/pricing/JsonFilePriceHistorySourceTest.java`. Cover:
  - it parses the file once;
  - each read calls `LatencySimulator` (stubbed);
  - a ticker missing from the file yields an empty history;
  - `generate: false` with a missing file fails.
- [X] T025 [P] [US1] `src/test/java/com/challenge/fintual/marketdata/infrastructure/pricing/SimulatedCurrentPriceProviderTest.java`. Cover:
  - a cold ticker costs about max(history, price) latency, not their sum (research R5);
  - 10 cold tickers with stubbed latencies `{min: 50, max: 200}` ms (both price and history) finish in ≤ 200 ms × 1.2 (SC-001);
  - two calls for the same ticker draw two variations and pay the price latency twice, so current prices are never cached (spec US1 scenario 7);
  - a ticker without history throws `PriceUnavailableException` (FR-006).
- [X] T026 [P] [US1] `src/test/java/com/challenge/fintual/marketdata/infrastructure/pricing/CachedLastClosePriceProviderTest.java`. Cover: one call returns several tickers, a ticker without history is omitted (FR-009), and reads go through the cache.
- [X] T027 [P] [US1] `src/test/java/com/challenge/fintual/marketdata/infrastructure/persistence/InMemoryStockAvailabilityRepositoryTest.java`. Cover:
  - concurrent all-or-nothing and up-to reservations of one ticker that together exceed its units never reserve more than available;
  - reserve and return keep `0 ≤ available ≤ max`;
  - timeouts on the concurrent tests (FR-010, NFR-003).
- [X] T028 [P] [US1] Use-case tests under `src/test/java/com/challenge/fintual/marketdata/application/usecases/`, with Mockito-mocked outbound ports: `GetCurrentPricesUseCaseTest`, `GetLastClosePricesUseCaseTest`, `ReserveUnitsUseCaseTest`, `ReturnUnitsUseCaseTest`, `GetStockAvailabilityUseCaseTest`, `FindStocksUseCaseTest` and `ListStocksUseCaseTest`. Each covers an unknown ticker → `UnknownStockException`, and `GOVT` → unknown.
- [X] T029 [P] [US1] `src/test/java/com/challenge/fintual/marketdata/infrastructure/config/MarketDataPropertiesTest.java`. Use `ApplicationContextRunner` so every invalid value in contracts/configuration.md (market-data rows) fails at binding, and the defaults bind (NFR-009; spec US1 scenario 12).
- [X] T030 [P] [US1] `src/test/java/com/challenge/fintual/e2e/marketdata/FixedPriceVariationSource.java` (a `@Primary` test bean whose variations Given steps set, falling back to 0.00) and its registration through a `@TestConfiguration` imported by `CucumberSpringConfiguration` (`testing.md`, "Predictable e2e").
- [X] T031 [US1] `src/test/resources/features/marketdata/market_data.feature` and `src/test/java/com/challenge/fintual/e2e/marketdata/MarketDataSteps.java`. The steps call the Market Data inbound ports from the Spring context (research R13). Cover spec US1 scenarios 1, 3, 6 and 10: the catalog has no `GOVT`; multi-ticker current prices with fixed variations; last closes from the e2e JSON; reserve and return units. Depends on T006 and T030.

### Implementation for User Story 1

- [X] T032 [P] [US1] `src/main/java/com/challenge/fintual/marketdata/domain/Stock.java` (data-model.md › `Stock.id`, `Stock.ticker`).
- [X] T033 [P] [US1] `src/main/java/com/challenge/fintual/marketdata/domain/StockAvailability.java` (data-model.md › `StockAvailability.id`, `StockAvailability.ticker`, `StockAvailability.maxUnits`, `StockAvailability.availableUnits`; methods as listed there).
- [X] T034 [P] [US1] `src/main/java/com/challenge/fintual/marketdata/domain/PriceHistory.java` and `DailyClose.java` (data-model.md › `PriceHistory.id`, `PriceHistory.ticker`, `PriceHistory.closes`, `DailyClose.date`, `DailyClose.close`).
- [X] T035 [P] [US1] `src/main/java/com/challenge/fintual/marketdata/domain/VariationBand.java` and `CurrentPrice.java` (data-model.md › `VariationBand.maxPercent`, `VariationBand.probability`; FR-006).
- [X] T036 [P] [US1] `src/main/java/com/challenge/fintual/marketdata/domain/exceptions/UnknownStockException.java` and `PriceUnavailableException.java`, both extending `DomainException` (FR-006; research R14).
- [X] T037 [US1] Outbound ports in `src/main/java/com/challenge/fintual/marketdata/application/ports/out/`: `StockCatalogRepository`, `StockAvailabilityRepository` (with `update(ticker, Function<StockAvailability, T>)`, atomic), `CurrentPriceProvider`, `LastClosePriceProvider`, `PriceVariationSource` and `PriceHistorySource` (plan.md; research R5–R7). Depends on T032–T035.
- [X] T038 [US1] Inbound ports and records in `src/main/java/com/challenge/fintual/marketdata/application/ports/in/`: `GetCurrentPricesPort`, `GetLastClosePricesPort`, `ReserveUnitsPort`, `ReturnUnitsPort`, `GetStockAvailabilityPort`, `FindStocksPort`, `ListStocksPort`, with their Query/Command/result records exactly as in contracts/ports.md, "Market Data".
- [X] T039 [P] [US1] `src/main/java/com/challenge/fintual/marketdata/infrastructure/config/MarketDataProperties.java`: a `@ConfigurationProperties("market-data")` record (with nested records) validated in compact constructors, per the market-data rows of contracts/configuration.md (research R10). T029 must fail first.
- [X] T040 [P] [US1] `src/main/java/com/challenge/fintual/marketdata/infrastructure/persistence/ClasspathStockCatalogRepository.java`: loads `marketdata/nasdaq-100.txt` once and offers lookup by ticker and a sorted list.
- [X] T041 [US1] `src/main/java/com/challenge/fintual/marketdata/infrastructure/persistence/InMemoryStockAvailabilityRepository.java`: one `StockAvailability` per catalog ticker at `max-units-per-stock`, and `update` via `ConcurrentHashMap.compute`, whose lambda never calls out (research R7). Depends on T039 and T040.
- [X] T042 [P] [US1] `src/main/java/com/challenge/fintual/marketdata/infrastructure/pricing/LatencySimulator.java`: sleeps a uniform random time in a `{min, max}` range; replaceable in tests.
- [X] T043 [US1] `src/main/java/com/challenge/fintual/marketdata/infrastructure/pricing/PriceHistoryGenerator.java`: generates the history in catalog order with `SimulationProperties.randomFor("price-history")` and the `Clock`, applying `starting-price`, `daily-variation-percent` and `min-close`, and writes the JSON file (research R2, R3; NFR-002). Depends on T039 and T040.
- [X] T044 [US1] `src/main/java/com/challenge/fintual/marketdata/infrastructure/pricing/JsonFilePriceHistorySource.java`, which implements `PriceHistorySource`:
  - generates the file through T043 unless `generate: false`;
  - resolves `file` as a Spring resource;
  - parses it once, lazily, into an immutable map;
  - each read calls `LatencySimulator` (price-history latency), then does an O(1) lookup (research R2).
- [X] T045 [US1] `src/main/java/com/challenge/fintual/marketdata/infrastructure/pricing/LruPriceHistoryCache.java`: access-ordered `LinkedHashMap` with `removeEldestEntry`, one `ReentrantLock` around every map operation, a future per ticker, the load outside the lock, and a failed future removed (research R6; NFR-010). Depends on T044.
- [X] T046 [P] [US1] `src/main/java/com/challenge/fintual/marketdata/infrastructure/pricing/MarketDataExecutorConfig.java`: an `ExecutorService` bean from `Executors.newVirtualThreadPerTaskExecutor()`, closed on shutdown (research R5).
- [X] T047 [P] [US1] `src/main/java/com/challenge/fintual/marketdata/infrastructure/pricing/RandomPriceVariationSource.java`, which implements `PriceVariationSource`: band by probability, then direction 50/50, then a value uniform in hundredths within the band limits, using `SimulationProperties.randomFor("current-price")` (research R4).
- [X] T048 [US1] `src/main/java/com/challenge/fintual/marketdata/infrastructure/pricing/SimulatedCurrentPriceProvider.java`, which implements `CurrentPriceProvider`. Per ticker on the executor, it combines (`thenCombine`) the current-price latency with `cache.get(ticker)`, then applies `CurrentPrice` with a variation from `PriceVariationSource`. It joins all results; a ticker without history throws `PriceUnavailableException` (FR-006; research R5, R14). Depends on T045–T047.
- [X] T049 [US1] `src/main/java/com/challenge/fintual/marketdata/infrastructure/pricing/CachedLastClosePriceProvider.java`, which implements `LastClosePriceProvider`: parallel per ticker over the cache, omitting tickers without history (FR-009). Depends on T045 and T046.
- [X] T050 [US1] Price use cases in `src/main/java/com/challenge/fintual/marketdata/application/usecases/`: `GetCurrentPricesUseCase` and `GetLastClosePricesUseCase` (`@UseCase`; they reject unknown tickers via `StockCatalogRepository`, then delegate to the providers). Depends on T037 and T038.
- [X] T051 [US1] Units and catalog use cases in `src/main/java/com/challenge/fintual/marketdata/application/usecases/`: `ReserveUnitsUseCase` (`ALL_OR_NOTHING` or `UP_TO`), `ReturnUnitsUseCase`, `GetStockAvailabilityUseCase`, `FindStocksUseCase` and `ListStocksUseCase`, which returns `StockList` (FR-010; contracts/ports.md). Javadoc on `ReserveUnitsCommand.mode` records the mapping `ALL_OR_NOTHING` = FILL_OR_KILL and `UP_TO` = IMMEDIATE_OR_CANCEL, so Market Data never sees order types. Depends on T037, T038 and T041.
- [X] T052 [US1] Market Data logging: INFO when the history is generated (ticker count, file path), DEBUG on cache miss and eviction, INFO on each reservation and return (ticker, quantity). Add it in T041, T044, T045 and T051 (research R12).

**Checkpoint**: T019–T031 pass. US1 works on its own (the MVP).

---

## Phase 4: User Story 2 — Investors, accounts, portfolio view and deposits (Priority: P2)

**Goal**: create an investor with its account and empty portfolio, view the portfolio, and deposit money (FR-001, FR-002, FR-003, FR-012).

**Independent Test**: over HTTP, create an investor, view the portfolio (no holdings; `GOVT` = initial balance), deposit, and view again. Spec US2 scenarios 1–8 pass. No price lookup is involved.

### Tests for User Story 2 ⚠️ (write first, must fail)

- [X] T053 [P] [US2] `src/test/java/com/challenge/fintual/accounts/domain/AccountTest.java` and `DepositTest.java`. Cover:
  - an initial balance of 0.00 is valid; a negative one, or one with more than 2 decimals, is rejected;
  - `increase` and `decrease`, with `decrease` beyond the balance throwing `InsufficientFundsException`;
  - a deposit amount of 0, a negative amount or 10.005 is rejected.
- [X] T054 [P] [US2] `src/test/java/com/challenge/fintual/investors/domain/InvestorTest.java`: a blank name is rejected.
- [X] T055 [P] [US2] `src/test/java/com/challenge/fintual/accounts/infrastructure/persistence/InMemoryAccountRepositoryTest.java`. Cover:
  - 100 concurrent deposits of 10.00 end at exactly 1000.00 (spec US2 scenario 8);
  - concurrent increases and decreases never lose an update;
  - load returns a copy;
  - timeouts.
- [X] T056 [P] [US2] Accounts use-case tests in `src/test/java/com/challenge/fintual/accounts/application/usecases/`: `OpenAccountUseCaseTest` (a second account for the same investor is rejected), `DepositUseCaseTest` (unknown account → `AccountNotFoundException`; record with id, account id, amount and timestamp from a fixed `Clock`; a retry creates a second deposit), `GetBalanceUseCaseTest`, `DecreaseBalanceUseCaseTest` and `IncreaseBalanceUseCaseTest`.
- [X] T057 [P] [US2] `src/test/java/com/challenge/fintual/investors/application/usecases/CreateInvestorUseCaseTest.java`: the order is open account → create portfolio → save investor, and the three ids are returned.
- [X] T058 [P] [US2] Portfolio Management tests:
  - `src/test/java/com/challenge/fintual/portfoliomanagement/application/usecases/CreatePortfolioUseCaseTest.java` and `GetPortfolioUseCaseTest.java`: the view returns holdings sorted by ticker and the `GOVT` balance, read under the account lock; an unknown id → `PortfolioNotFoundException`.
  - `src/test/java/com/challenge/fintual/portfoliomanagement/infrastructure/concurrency/ReentrantLockAccountLocksTest.java`: mutual exclusion per account, and independence across accounts.
- [X] T059 [P] [US2] Controller slices (`@WebMvcTest`):
  - `src/test/java/com/challenge/fintual/entrypoints/api/investors/InvestorPostControllerTest.java`: 201 with three ids; an `initialBalance` of `1000` shows as `1000.00` in the portfolio view; 400 for a missing name, a negative balance or 10.555.
  - `src/test/java/com/challenge/fintual/entrypoints/api/accounts/DepositPostControllerTest.java`: 201 with id, amount and balance; 400 for 0, a negative amount or 10.555; 10.500 accepted and returned as `amount: 10.50`; 404 for an unknown account.
  - `src/test/java/com/challenge/fintual/entrypoints/api/portfoliomanagement/PortfolioGetControllerTest.java`: 200 and 404.
- [X] T060 [P] [US2] E2E: `src/test/resources/features/investors/create_investor.feature`, `src/test/resources/features/accounts/deposits.feature`, and steps in `src/test/java/com/challenge/fintual/e2e/investors/InvestorSteps.java` and `src/test/java/com/challenge/fintual/e2e/accounts/DepositSteps.java`. Cover spec US2 scenarios 1–7 over HTTP.

### Implementation for User Story 2

- [X] T061 [P] [US2] `src/main/java/com/challenge/fintual/accounts/domain/Account.java` (data-model.md › `Account.id`, `Account.investorId`, `Account.balance`; methods as listed there). The opening balance is stored through `Amounts.normalize`.
- [X] T062 [P] [US2] `src/main/java/com/challenge/fintual/accounts/domain/Deposit.java` (data-model.md › `Deposit.id`, `Deposit.accountId`, `Deposit.amount`, `Deposit.timestamp`). The amount is stored through `Amounts.normalize`.
- [X] T063 [P] [US2] Accounts exceptions in `src/main/java/com/challenge/fintual/accounts/domain/exceptions/`: `InsufficientFundsException`, `InvalidAmountException`, `AccountAlreadyExistsException` (all `DomainException`) and `AccountNotFoundException` (`NotFoundException`).
- [X] T064 [US2] Accounts ports: `src/main/java/com/challenge/fintual/accounts/application/ports/in/` (`OpenAccountPort`, `DepositPort`, `GetBalancePort`, `DecreaseBalancePort`, `IncreaseBalancePort` and their records, as in contracts/ports.md, "Accounts") and `src/main/java/com/challenge/fintual/accounts/application/ports/out/` (`AccountRepository` with an atomic `update(accountId, change)` and `findByInvestorId`; `DepositRepository`). Depends on T061–T063.
- [X] T065 [US2] `src/main/java/com/challenge/fintual/accounts/infrastructure/persistence/InMemoryAccountRepository.java` (`ConcurrentHashMap.compute`, stores and returns copies; research R7) and `InMemoryDepositRepository.java`. Depends on T064.
- [X] T066 [US2] Accounts use cases in `src/main/java/com/challenge/fintual/accounts/application/usecases/`: `OpenAccountUseCase`, `DepositUseCase` (uses `Clock`; logs an INFO line with deposit id, account id and amount, and each rejection), `GetBalanceUseCase`, `DecreaseBalanceUseCase` and `IncreaseBalanceUseCase` (FR-002, FR-012; research R12). Depends on T064 and T065.
- [X] T067 [P] [US2] `src/main/java/com/challenge/fintual/investors/domain/Investor.java` (data-model.md › `Investor.id`, `Investor.name`, `Investor.accountId`, `Investor.portfolioId`) and `src/main/java/com/challenge/fintual/investors/domain/exceptions/InvalidInvestorException.java`.
- [X] T068 [P] [US2] `src/main/java/com/challenge/fintual/portfoliomanagement/domain/Portfolio.java` (data-model.md › `Portfolio.id`, `Portfolio.accountId`, `Portfolio.holdings`, `Portfolio.targetAllocation`, which stays null until US4; plus `copy()`), `src/main/java/com/challenge/fintual/portfoliomanagement/domain/Holding.java` (data-model.md › `Holding.id`, `Holding.ticker`, `Holding.quantity`) and `src/main/java/com/challenge/fintual/portfoliomanagement/domain/exceptions/PortfolioNotFoundException.java`. Javadoc on `Holding` explains the deviation "holdings by ticker" (`.claude/CLAUDE.md`).
- [X] T069 [US2] Portfolio Management ports:
  - `src/main/java/com/challenge/fintual/portfoliomanagement/application/ports/in/`: `CreatePortfolioPort` and `GetPortfolioPort`, with their records (contracts/ports.md).
  - `src/main/java/com/challenge/fintual/portfoliomanagement/application/ports/out/`: `PortfolioRepository`, `AccountLocks` (`withLock(accountId, Supplier<T>)`) and `AccountBalances` (`balanceOf` for now).
  - Depends on T068.
- [X] T070 [US2] Portfolio Management adapters:
  - `src/main/java/com/challenge/fintual/portfoliomanagement/infrastructure/persistence/InMemoryPortfolioRepository.java` (stores and returns copies);
  - `src/main/java/com/challenge/fintual/portfoliomanagement/infrastructure/concurrency/ReentrantLockAccountLocks.java`;
  - `src/main/java/com/challenge/fintual/portfoliomanagement/infrastructure/acl/AccountsAccountBalances.java`, which calls `GetBalancePort`.
  - Research R7. Depends on T066 and T069.
- [X] T071 [US2] `src/main/java/com/challenge/fintual/portfoliomanagement/application/usecases/CreatePortfolioUseCase.java` and `GetPortfolioUseCase.java` (the view is read under the account lock; FR-003). Depends on T070.
- [X] T072 [US2] Investors ports and adapters:
  - `src/main/java/com/challenge/fintual/investors/application/ports/in/CreateInvestorPort.java` with its records;
  - `src/main/java/com/challenge/fintual/investors/application/ports/out/InvestorRepository.java`, `AccountOpener.java` and `PortfolioCreator.java`;
  - `src/main/java/com/challenge/fintual/investors/infrastructure/persistence/InMemoryInvestorRepository.java`;
  - `src/main/java/com/challenge/fintual/investors/infrastructure/acl/AccountsAccountOpener.java` (calls `OpenAccountPort`) and `PortfolioManagementPortfolioCreator.java` (calls `CreatePortfolioPort`).
  - Depends on T066, T067 and T071.
- [X] T073 [US2] `src/main/java/com/challenge/fintual/investors/application/usecases/CreateInvestorUseCase.java` (FR-001; orchestration order per data-model.md › Investor). Depends on T072.
- [X] T074 [US2] Controllers and DTOs, each with `@Operation`, `@ApiResponse(ProblemDetail)` and `@Schema` examples (`api.md`; contracts/openapi.yaml):
  - `src/main/java/com/challenge/fintual/entrypoints/api/investors/InvestorPostController.java`, with `dto/CreateInvestorRequest.java` and `dto/InvestorResponse.java`;
  - `src/main/java/com/challenge/fintual/entrypoints/api/accounts/DepositPostController.java`, with `dto/DepositRequest.java` and `dto/DepositResponse.java`;
  - `src/main/java/com/challenge/fintual/entrypoints/api/portfoliomanagement/PortfolioGetController.java`, with `dto/PortfolioResponse.java`.
  - Depends on T015, T071 and T073.

**Checkpoint**: T053–T060 pass. US1 and US2 each work on their own.

---

## Phase 5: User Story 3 — Buy and sell orders (Priority: P3)

**Goal**: FILL_OR_KILL and IMMEDIATE_OR_CANCEL buys, funds checked against the fillable quantity, and sells, all thread-safe (FR-003, FR-004, FR-005, FR-010).

**Independent Test**: with US1 and US2 in place, create an investor with a known balance and place orders with fixed variations and controlled units; check the order status, the portfolio view and the available units. Spec US3 scenarios 1–11 pass.

### Tests for User Story 3 ⚠️ (write first, must fail)

- [X] T075 [P] [US3] `src/test/java/com/challenge/fintual/portfoliomanagement/domain/PortfolioTest.java` (orders part) and `OrderTest.java`. Cover:
  - `addStocks` creates or increases a holding;
  - `removeStocks` beyond the holding, or for a ticker not held, throws `InsufficientHoldingsException`;
  - a holding is removed at 0;
  - quantity ≤ 0 throws `InvalidOrderException`;
  - the status is derived from requested and executed quantities (data-model.md › Order, "State").
- [X] T076 [P] [US3] `src/test/java/com/challenge/fintual/portfoliomanagement/application/usecases/BuyStocksUseCaseTest.java`, with Mockito ports. Cover:
  - FILL_OR_KILL filled;
  - FILL_OR_KILL short of units → CANCELLED, with no balance, holding or units change;
  - IMMEDIATE_OR_CANCEL partial (3 of 5);
  - IMMEDIATE_OR_CANCEL with 0 available → CANCELLED;
  - funds checked against the fillable quantity (balance 300.00 → PARTIALLY_FILLED 3; balance 250.00 → `InsufficientFundsException`, nothing changes);
  - `GOVT` or an unknown ticker → `UnknownStockException`;
  - the price is fetched before the account lock (Mockito `InOrder`);
  - the balance is decreased by the reserved × price amount, truncated (research R7).
- [X] T077 [P] [US3] `src/test/java/com/challenge/fintual/portfoliomanagement/application/usecases/SellStocksUseCaseTest.java`. Cover:
  - a sale of 2 of 5 at 120.00 → balance +240.00 and 2 units returned;
  - selling more than held, or a ticker not held → `InsufficientHoldingsException`, nothing changes;
  - the order is remove holding → increase balance → return units.
- [X] T078 [P] [US3] `src/test/java/com/challenge/fintual/portfoliomanagement/application/usecases/OrdersConcurrencyTest.java`, with the real in-memory adapters of all contexts and stubbed prices. Cover every `testing.md` money-and-units case:
  - concurrent buys on one account never overspend (two 600.00 buys on a 1000.00 balance → exactly one executes);
  - concurrent sells never sell more than held;
  - concurrent buys of one ticker from different accounts never exceed the units (FILL_OR_KILL all or nothing, IMMEDIATE_OR_CANCEL partial);
  - concurrent deposits and buys lose no update;
  - every successful reservation is matched by its balance decrease;
  - all tests run under a timeout (deadlock detection).
- [X] T079 [P] [US3] `src/test/java/com/challenge/fintual/entrypoints/api/portfoliomanagement/OrderPostControllerTest.java`. Cover:
  - 201 with FILLED, PARTIALLY_FILLED and CANCELLED;
  - 400 for a BUY without `type`, a SELL with `type`, an unknown `side`, quantity 0, a negative quantity or a fractional quantity;
  - 404 for an unknown portfolio;
  - 422 for insufficient funds or holdings.
- [X] T080 [P] [US3] `src/test/resources/features/portfoliomanagement/orders.feature` and `src/test/java/com/challenge/fintual/e2e/portfoliomanagement/OrderSteps.java`. Cover:
  - deposit → buy → `GET /api/v1/portfolios/{id}` (`testing.md` mandatory);
  - FILL_OR_KILL cancelled and IMMEDIATE_OR_CANCEL partially filled, with units reduced through another investor's buys;
  - selling more than held → 422.

### Implementation for User Story 3

- [X] T081 [P] [US3] Extend `src/main/java/com/challenge/fintual/portfoliomanagement/domain/Portfolio.java` with `addStocks` and `removeStocks` (data-model.md › `Portfolio.holdings`, `Holding.quantity`). Add `src/main/java/com/challenge/fintual/portfoliomanagement/domain/exceptions/InsufficientHoldingsException.java`, `InvalidOrderException.java` and `UnknownStockException.java` (all `DomainException`).
- [X] T082 [P] [US3] `src/main/java/com/challenge/fintual/portfoliomanagement/domain/Order.java` (data-model.md › `Order.id`, `Order.portfolioId`, `Order.side`, `Order.type`, `Order.ticker`, `Order.requestedQuantity`, `Order.executedQuantity`, `Order.price`, `Order.amount`, `Order.status`; transitions per data-model.md › Order, "State").
- [X] T083 [US3] Ports:
  - `src/main/java/com/challenge/fintual/portfoliomanagement/application/ports/in/`: `BuyStocksPort` and `SellStocksPort`, with `BuyStocksCommand`, `SellStocksCommand` and `OrderResult` (contracts/ports.md).
  - `src/main/java/com/challenge/fintual/portfoliomanagement/application/ports/out/`: `CurrentPriceProvider`, `StockUnits` (`available`, `reserve(ticker, qty, mode)`, `returnUnits`) and `StockCatalog` (`unknownOf(tickers)`).
  - Extend `AccountBalances` with `decrease` and `increase`.
  - Depends on T081 and T082.
- [X] T084 [US3] ACL adapters in `src/main/java/com/challenge/fintual/portfoliomanagement/infrastructure/acl/`:
  - `MarketDataCurrentPriceProvider` (calls `GetCurrentPricesPort`);
  - `MarketDataStockUnits` (calls `GetStockAvailabilityPort`, `ReserveUnitsPort` and `ReturnUnitsPort`);
  - `MarketDataStockCatalog` (calls `FindStocksPort`);
  - extend `AccountsAccountBalances` (calls `DecreaseBalancePort` and `IncreaseBalancePort`).
  - Translate Market Data's `UnknownStockException` into this context's own. Depends on T051, T066 and T083.
- [X] T085 [US3] `src/main/java/com/challenge/fintual/portfoliomanagement/application/usecases/BuyStocksUseCase.java`. It fetches the price first, then runs the research R7 "Buy sequence" under `AccountLocks`, and logs INFO for the order and for each rejection (FR-004, clarified 2026-12-26; research R12). Depends on T084.
- [X] T086 [US3] `src/main/java/com/challenge/fintual/portfoliomanagement/application/usecases/SellStocksUseCase.java`. It fetches the price first, then runs the research R7 "Sell sequence" under `AccountLocks`, with logging (FR-003, FR-004). Depends on T084.
- [X] T087 [US3] `src/main/java/com/challenge/fintual/entrypoints/api/portfoliomanagement/OrderPostController.java` with `dto/CreateOrderRequest.java` and `dto/OrderResponse.java`. It dispatches by `side` to `BuyStocksPort` or `SellStocksPort`, checks the request with `RequestChecks`, and carries the OpenAPI annotations (contracts/openapi.yaml, `placeOrder`). Depends on T085 and T086.

**Checkpoint**: T075–T080 pass. US1–US3 each work on their own.

---

## Phase 6: User Story 4 — Target allocation and rebalance (Priority: P4)

**Goal**: set or replace an allocation, and get the read-only rebalance report (FR-011, FR-007, clarified 2026-12-26).

**Independent Test**: give a portfolio known holdings and fixed variations, set an allocation, request the rebalance, compare it with the hand-computed report, and check that the view is unchanged. Spec US4 scenarios 1–13 pass.

### Tests for User Story 4 ⚠️ (write first, must fail)

- [X] T088 [P] [US4] `src/test/java/com/challenge/fintual/portfoliomanagement/domain/TargetAllocationTest.java`. Cover:
  - 40/60 accepted;
  - sums of 99.99 and 100.01 rejected;
  - a weight of 0 or a negative weight rejected;
  - a weight with 3 decimals rejected;
  - `GOVT` rejected;
  - a duplicate ticker rejected;
  - an empty list rejected.
- [X] T089 [P] [US4] `src/test/java/com/challenge/fintual/portfoliomanagement/domain/RebalanceCalculatorTest.java`. Cover every FR-007 edge case and spec US4 scenarios 4–11:
  - the 10 AAPL / 0 META example → SELL 5 (500.00), BUY 10 (500.00);
  - 55/45 against 50/50 → empty (exactly 5 points);
  - a ticker held but not in the allocation is sold entirely;
  - a ticker in the allocation but not held → BUY only;
  - drops of 7.00, 13.00 and 20.00 fall in the lower level;
  - a 10% drop turns a SELL into HOLD and keeps a BUY;
  - 15% → HOLD; 25% → REVIEW, with quantity 0 and amount 0.00;
  - a rising price counts as a 0% drop;
  - a missing last close is rejected as a precondition violation (`IllegalArgumentException`; FR-006, FR-007);
  - a Severe or Extreme drop on a ticker absent from the allocation → HOLD or REVIEW, with the other suggestions unchanged;
  - an empty portfolio → empty report with an invested value of 0.00;
  - a BUY difference below one share → omitted;
  - the order is SELL, BUY, HOLD, REVIEW, then ticker (research R8).
- [X] T090 [P] [US4] Use-case tests in `src/test/java/com/challenge/fintual/portfoliomanagement/application/usecases/`:
  - `SetAllocationUseCaseTest`: an unknown ticker → `UnknownStockException`; the allocation is replaced as a whole; holdings and balance are untouched; it runs under the account lock.
  - `GetRebalanceUseCaseTest`: no allocation → `AllocationNotDefinedException`; current prices and last closes are each requested exactly once, for held ∪ allocation; the report is read-only (no save, no reserve, no balance call).
- [X] T091 [P] [US4] `src/test/java/com/challenge/fintual/portfoliomanagement/infrastructure/config/PortfolioPropertiesTest.java` (`ApplicationContextRunner`): levels not ascending, a negative band, or more than 2 decimals fail at startup (contracts/configuration.md, `portfolio.rebalance`).
- [X] T092 [P] [US4] Controller slices:
  - `src/test/java/com/challenge/fintual/entrypoints/api/portfoliomanagement/AllocationPutControllerTest.java`: 200; 400 for an empty or malformed body; 404; 422.
  - `src/test/java/com/challenge/fintual/entrypoints/api/portfoliomanagement/RebalanceGetControllerTest.java`: 200 with the report shape; 404; 422 without an allocation.
- [X] T093 [P] [US4] `src/test/resources/features/portfoliomanagement/allocation.feature`, `src/test/resources/features/portfoliomanagement/rebalance.feature` and `src/test/java/com/challenge/fintual/e2e/portfoliomanagement/RebalanceSteps.java`. With fixed variations, cover spec US4 scenarios 1–5, 7 and 12, including the check that the portfolio view is identical before and after the rebalance.
- [X] T094 [P] [US4] `src/test/java/com/challenge/fintual/portfoliomanagement/application/usecases/RebalancePerformanceTest.java`: with the real Market Data adapters and default latencies, a 6-ticker rebalance takes ≤ 2.5 s cold and ≤ 1.5 s warm (SC-002). Wire the Market Data adapters by hand in plain JUnit (no Spring context, `testing.md`). The SC-002 limits already leave margin over the expected ~1.0 s cold / ~0.1 s warm, so do not tighten them.

### Implementation for User Story 4

- [X] T095 [US4] `src/main/java/com/challenge/fintual/portfoliomanagement/domain/TargetAllocation.java` (data-model.md › `TargetAllocation.id`, `TargetAllocation.weights`) and `src/main/java/com/challenge/fintual/portfoliomanagement/domain/exceptions/InvalidAllocationException.java` and `AllocationNotDefinedException.java`. Extend `Portfolio.java` with `replaceAllocation` and `requireAllocation` (data-model.md › `Portfolio.targetAllocation`).
- [X] T096 [P] [US4] `src/main/java/com/challenge/fintual/portfoliomanagement/domain/RebalanceReport.java` and `RebalanceSuggestion.java` (data-model.md › `RebalanceReport.portfolioId`, `RebalanceReport.investedValue`, `RebalanceReport.suggestions`, `RebalanceSuggestion.ticker`, `RebalanceSuggestion.action`, `RebalanceSuggestion.quantity`, `RebalanceSuggestion.amount`, `RebalanceSuggestion.dropPercent`, `RebalanceSuggestion.level`).
- [X] T097 [US4] `src/main/java/com/challenge/fintual/portfoliomanagement/domain/RebalanceCalculator.java`: a pure domain service implementing research R8 (FR-007). It requires a last close for every ticker (FR-006 precondition). Its Javadoc explains why the rebalance is a domain service and not a `Portfolio` method (`domain.md`). Depends on T095 and T096.
- [X] T098 [US4] Ports:
  - `src/main/java/com/challenge/fintual/portfoliomanagement/application/ports/in/`: `SetAllocationPort` and `GetRebalancePort`, with `SetAllocationCommand`, `WeightEntry`, `AllocationView`, `GetRebalanceQuery`, `RebalanceView` and `SuggestionView` (contracts/ports.md).
  - `src/main/java/com/challenge/fintual/portfoliomanagement/application/ports/out/`: `LastClosePriceProvider` and `RebalanceSettings`.
  - Depends on T097.
- [X] T099 [US4] Adapters:
  - `src/main/java/com/challenge/fintual/portfoliomanagement/infrastructure/config/PortfolioProperties.java`, a `@ConfigurationProperties("portfolio")` record validated per contracts/configuration.md;
  - `src/main/java/com/challenge/fintual/portfoliomanagement/infrastructure/config/PortfolioRebalanceSettings.java`, which implements `RebalanceSettings`;
  - `src/main/java/com/challenge/fintual/portfoliomanagement/infrastructure/acl/MarketDataLastClosePriceProvider.java`, which calls `GetLastClosePricesPort`.
  - Depends on T098.
- [X] T100 [US4] `src/main/java/com/challenge/fintual/portfoliomanagement/application/usecases/SetAllocationUseCase.java`: validates the catalog via `StockCatalog`, then replaces the allocation under `AccountLocks` (FR-011). Depends on T084 and T099.
- [X] T101 [US4] `src/main/java/com/challenge/fintual/portfoliomanagement/application/usecases/GetRebalanceUseCase.java`. It loads a snapshot, requires an allocation, requests current prices once and last closes once for held ∪ allocation, and calls `RebalanceCalculator` with the thresholds from `RebalanceSettings`. It never saves (FR-007). Its Javadoc notes that this is the challenge's "rebalance method". Depends on T097–T099.
- [X] T102 [US4] `src/main/java/com/challenge/fintual/entrypoints/api/portfoliomanagement/AllocationPutController.java` (with `dto/SetAllocationRequest.java` and `dto/AllocationResponse.java`) and `RebalanceGetController.java` (with `dto/RebalanceResponse.java`), with OpenAPI annotations (contracts/openapi.yaml, `setAllocation` and `getRebalance`). Depends on T100 and T101.

**Checkpoint**: T088–T094 pass. US1–US4 each work on their own.

---

## Phase 7: User Story 5 — Startup data seeding (Priority: P5)

**Goal**: N simulated investors at every start, with balances, holdings (units reserved, no prices, no balance change) and allocations; repeatable with a seed (NFR-008).

**Independent Test**: start with seed 42, check the counts, ranges, allocations and units; restart and compare. Spec US5 scenarios 1–6 pass.

### Tests for User Story 5 ⚠️ (write first, must fail)

- [X] T103 [P] [US5] `src/test/java/com/challenge/fintual/portfoliomanagement/application/usecases/SeedHoldingsUseCaseTest.java`. Cover:
  - it reserves each holding ALL_OR_NOTHING;
  - it never calls price ports or `AccountBalances.decrease`;
  - a failed reservation throws `InsufficientUnitsException`;
  - it runs under the account lock.
- [X] T104 [P] [US5] `src/test/java/com/challenge/fintual/entrypoints/jobs/config/SeedingPropertiesTest.java` (`ApplicationContextRunner`): every invalid seeding value in contracts/configuration.md fails at startup.
- [X] T105 [P] [US5] `src/test/java/com/challenge/fintual/entrypoints/jobs/StartupDataSeederTest.java`, with mocked inbound ports and a fixed seed. Cover:
  - 10 investors;
  - balances within `initial-balance`, 2 decimals;
  - 2–5 holdings of 1–5 units;
  - the allocation is the held tickers + 1 ticker not held, with equal weights and the remainder on the last (e.g. 33.33 / 33.33 / 33.34), adding up to 100.00;
  - the same seed produces identical tickers, quantities, balances and weights (SC-007);
  - `investors × units-per-holding.max > max-units-per-stock` throws before any port is called (research R10, R11).
- [X] T106 [P] [US5] `src/test/resources/features/seeding/seeding.feature` and `src/test/java/com/challenge/fintual/e2e/seeding/SeedingSteps.java`. They read the seeded portfolio ids from `StartupDataSeeder#seededInvestors()`, then use HTTP to:
  - view each portfolio;
  - check the units reserved through `GetStockAvailabilityPort`;
  - deposit, buy, change the allocation and rebalance a seeded portfolio (spec US5 scenarios 1–3 and 5).

### Implementation for User Story 5

- [X] T107 [US5] `src/main/java/com/challenge/fintual/portfoliomanagement/application/ports/in/SeedHoldingsPort.java` with `SeedHoldingsCommand`, `src/main/java/com/challenge/fintual/portfoliomanagement/domain/exceptions/InsufficientUnitsException.java`, and `src/main/java/com/challenge/fintual/portfoliomanagement/application/usecases/SeedHoldingsUseCase.java`. Under `AccountLocks`, it reserves each holding through `StockUnits` ALL_OR_NOTHING, then `addStocks` and saves; no price, no balance change (NFR-008; `architecture.md`). Depends on T084.
- [X] T108 [P] [US5] `src/main/java/com/challenge/fintual/entrypoints/jobs/config/SeedingProperties.java`: a `@ConfigurationProperties("seeding")` record validated per contracts/configuration.md.
- [X] T109 [US5] `src/main/java/com/challenge/fintual/entrypoints/jobs/StartupDataSeeder.java`, an `ApplicationRunner` implementing research R11:
  - it first checks units feasibility via `GetStockAvailabilityPort`;
  - it uses `SimulationProperties.randomFor("seeding")` and the `ListStocksPort` catalog order;
  - it calls `CreateInvestorPort` → `SeedHoldingsPort` → `SetAllocationPort`;
  - it keeps `seededInvestors()` for e2e and logs an INFO summary (tickers, quantities, balances).
  - Depends on T073, T100, T107 and T108.

**Checkpoint**: T103–T106 pass. All five stories work on their own.

---

## Phase 8: Polish & Cross-Cutting Concerns

**Purpose**: documentation (NFR-005), observability check (NFR-007), traceability (Principle I) and the final gate (NFR-006).

- [X] T110 [P] Create C4 diagrams in Mermaid and an additional version in .drawio within `docs/diagrams/` (refer to R15):
  - `c4-1-context.md`;
  - `c4-2-container.md`;
  - `c4-3-components-marketdata.md`, `c4-3-components-accounts.md`, `c4-3-components-investors.md` and `c4-3-components-portfoliomanagement.md`;
  - `dynamic-buy-order.md` (lock order and the price fetched before the lock);
  - `dynamic-rebalance.md` (parallel price calls, read-only).
- [X] T111 [P] Update `README.md`:
  - how to run (Docker and Maven), the endpoints and Swagger UI;
  - configuration (link to `INITIAL_REQUIREMENTS.md` NFR-009);
  - the two deliberate deviations from the challenge wording (holdings by ticker; rebalance as a domain service), with their reasons (`.claude/CLAUDE.md`; constitution Principle I);
  - links to `docs/diagrams/` and `docs/llm-conversations/`.
- [X] T112 [P] Write `src/test/java/com/challenge/fintual/shared/LoggingTest.java` with a Logback `ListAppender`: each order, deposit and rejection logs one INFO entry with its ids and its ticker and quantity or amount, and no entry contains a full request body (SC-010; NFR-007).
- [X] T113 [P] Check OpenAPI completeness: run the app, compare `/v3/api-docs` with `specs/001-portfolio-service-baseline/contracts/openapi.yaml`, and fix any missing `@Operation`, `@ApiResponse` or `@Schema` in `src/main/java/com/challenge/fintual/entrypoints/api/**`.
- [X] T114 Check Javadoc traceability: every class in `src/main/java/com/challenge/fintual/**/application/usecases/` and `**/domain/` cites its FR/NFR IDs (constitution Principle I). Add any that are missing. Also write `docs/traceability.md`, a table mapping each FR, NFR and SC to the test classes and features that verify it (SC-009).
- [X] T115 Make sure `src/test/java/com/challenge/fintual/FintualApplicationStarterIT.java` still loads the full context with the default `application.yaml` (seeding included).
- [X] T116 Run `./mvnw verify`. All unit, ArchUnit and e2e tests must pass and merged JaCoCo line coverage must be ≥ 80%. Add tests for any gap rather than lowering the threshold.
- [X] T117 Run the manual checks in `specs/001-portfolio-service-baseline/quickstart.md` (sections 2–4) against a running instance, and fix any mismatch.

---

## Dependencies & Execution Order

### Phase Dependencies

- **Setup (Phase 1)**: no dependencies. T006 depends on T003.
- **Foundational (Phase 2)**: depends on Setup. **Blocks every story.**
- **US1 (Phase 3)**: depends on Foundational only.
- **US2 (Phase 4)**: depends on Foundational only. It uses no Market Data and can run in parallel with US1.
- **US3 (Phase 5)**: depends on US1 (prices, units) and US2 (accounts, portfolio, locks).
- **US4 (Phase 6)**: depends on US1 (prices), US2 (portfolio) and T084 of US3 (`StockCatalog` ACL). Its domain tasks (T088, T089, T095–T097) can start right after Foundational.
- **US5 (Phase 7)**: depends on US2 (create investor), T084 of US3 (`StockUnits`) and US4 (set allocation).
- **Polish (Phase 8)**: depends on every story.

### User Story Dependency Graph

```text
Setup ─▶ Foundational ─┬─▶ US1 (P1) ─┐
                       └─▶ US2 (P2) ─┴─▶ US3 (P3) ─▶ US4 (P4) ─▶ US5 (P5) ─▶ Polish
                            (US4 domain: T088, T089, T095–T097 may start after Foundational)
```

### Within Each User Story

- Tests first; they must fail.
- Then domain entities, then ports, then adapters, then use cases, then controllers or jobs.
- A story is done at its checkpoint, before the next priority starts.

---

## Parallel Examples

```bash
# US1 tests: all different files
T019 StockAvailabilityTest · T020 PriceHistoryTest/CurrentPriceTest · T021 RandomPriceVariationSourceTest
T022 PriceHistoryGeneratorTest · T023 LruPriceHistoryCacheTest · T024 JsonFilePriceHistorySourceTest
T025 SimulatedCurrentPriceProviderTest · T026 CachedLastClosePriceProviderTest · T027 InMemoryStockAvailabilityRepositoryTest
T028 use-case tests · T029 MarketDataPropertiesTest · T030 FixedPriceVariationSource

# US1 domain, then independent adapters
T032 Stock · T033 StockAvailability · T034 PriceHistory · T035 VariationBand/CurrentPrice · T036 exceptions
T039 MarketDataProperties · T040 ClasspathStockCatalogRepository · T042 LatencySimulator · T046 executor · T047 variation source

# US1 and US2 can proceed in parallel after Foundational
US1: T019–T052    US2: T053–T074

# US2 domain across contexts
T061 Account · T062 Deposit · T063 exceptions · T067 Investor · T068 Portfolio/Holding

# US4 domain early (after Foundational), in parallel with US3
T088 TargetAllocationTest · T089 RebalanceCalculatorTest · T096 RebalanceReport  (T095 edits Portfolio.java: not in parallel with T081)
```

---

## Implementation Strategy

### MVP First (User Story 1)

1. Phase 1 Setup, then Phase 2 Foundational (`./mvnw test` green, ArchUnit active).
2. Phase 3 US1: the market simulation, cache and units, with every mandatory cache and units test.
3. **Stop and validate**: T019–T031 pass; `features/marketdata` is green.

### Incremental Delivery

1. Foundation → US1 (MVP: shared market) → US2 (investors, deposits, view; usable over HTTP) → US3 (trading) → US4 (allocation and rebalance, the challenge's core) → US5 (seeding) → Polish.
2. After each checkpoint, run `./mvnw verify` and update the C4 diagram of the contexts touched (constitution, "Technical and Documentation Constraints").

### Parallel Team Strategy

- After Foundational: developer A takes US1 and developer B takes US2. Developer C starts the US4 domain (T088, T089, T095–T097).
- Then US3 (A and B), US4 integration (C), and finally US5.

---

## Notes

- [P] means different files with no dependency on an incomplete task. Tasks that extend an existing file (T081, T084, T095) are not [P] against the task that created it.
- Commits and pushes are made by the user (constitution); "commit after each task" does not apply to the agent.
- Do not create or modify `CLAUDE.md` or `.claude/rules/**`, and do not run agent-context update scripts (constitution, "Protected files").
- `docs/llm-conversations/conversation.md` is updated only through `/save-conversation`.

---

## Phase 9: Convergence

- [X] T118 Log every rejection of the read use cases at INFO with its ids and reason, never the full request: in `src/main/java/com/challenge/fintual/portfoliomanagement/application/usecases/GetRebalanceUseCase.java` (`PortfolioNotFoundException` 404, `AllocationNotDefinedException` 422, propagated `PriceUnavailableException` 422) and `src/main/java/com/challenge/fintual/portfoliomanagement/application/usecases/GetPortfolioUseCase.java` (`PortfolioNotFoundException` 404), following the catch-log-rethrow pattern of `SetAllocationUseCase`. Add one test per case to `src/test/java/com/challenge/fintual/shared/LoggingTest.java`. Today `ApiExceptionHandler` does not log 404/422 because its Javadoc says the use case that threw them already did, which these two do not, per SC-010, NFR-007 (partial)
- [X] T119 Log the 400s that Spring detects before a controller runs (unreadable JSON, missing body, malformed path id, unsupported or missing API version) once at INFO, with method, path and reason and never the body. Do this in `src/main/java/com/challenge/fintual/entrypoints/api/ApiExceptionHandler.java`, e.g. by overriding `handleExceptionInternal`, and update its Javadoc to match. Cover it in `src/test/java/com/challenge/fintual/shared/LoggingTest.java` or `src/test/java/com/challenge/fintual/entrypoints/api/ApiExceptionHandlerTest.java`, per SC-010, NFR-007 (partial)
