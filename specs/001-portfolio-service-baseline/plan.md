# Implementation Plan: Portfolio Management Service Baseline

**Branch**: `develop` (spec dir `001-portfolio-service-baseline`) | **Date**: 2026-12-26 | **Spec**: [spec.md](./spec.md)

**Input**: Feature specification from `specs/001-portfolio-service-baseline/spec.md`

## Summary

Build the whole service defined by FR-001–FR-012 and NFR-001–NFR-011. It is a single Spring Boot REST service with four bounded contexts (`marketdata`, `accounts`, `investors`, `portfoliomanagement`) in hexagonal layers, all state in memory. Delivery follows the spec's priorities: Market Data first (catalog, simulated current prices and last closes, unit availability, LRU history cache with parallel lookups); then investors, accounts, deposits and the portfolio view; then buy and sell orders under per-account locks; then target allocations and the read-only rebalance as a pure domain service; and finally startup seeding.

Key technical choices (see [research.md](./research.md)):
- virtual-thread `CompletableFuture`s that combine the price latency and the history read per ticker;
- a `LinkedHashMap` LRU behind one `ReentrantLock` with a future per ticker;
- copy-on-load/save repositories with atomic per-key `compute` updates;
- configuration records validated in their constructors;
- Spring's built-in path API versioning.

## Technical Context

**Language/Version**: Java 25

**Primary Dependencies**: Spring Boot 4.2.1 (Web MVC, Jackson 3, Logback/SLF4J), springdoc-openapi 3.3.1. No new dependency is needed (research R10).

**Storage**: in memory only (NFR-001). `ConcurrentHashMap`-backed repositories that store and return copies. The price history is one JSON file generated at startup and read through a simulated-latency adapter (NFR-002, research R2).

**Testing**: JUnit Jupiter + Mockito (unit, Surefire), Spring `@WebMvcTest` slices, ArchUnit 1.5.1, Cucumber 8.1.0 + Gherkin (e2e, Failsafe, `RANDOM_PORT`, `e2e` profile), and JaCoCo 0.8.16 merged unit + e2e line coverage ≥ 80%.

**Target Platform**: JVM 25 on Linux (Docker image from the existing `Dockerfile`) or macOS for development.

**Project Type**: web service (REST API, no UI), single Maven module.

**Performance Goals**:
- SC-001: multi-ticker current prices (≤ 10 tickers) within max latency + 20%, even on a cold cache (research R5).
- SC-002: rebalance of ≤ 6 tickers within 2.5 s cold and 1.5 s warm.

**Constraints**:
- Thread-safe money, holdings and units paths with a fixed lock order (NFR-003, constitution IV).
- Money as `BigDecimal`, truncated (FR-005).
- No hardcoded business or simulation values (NFR-009).
- No authentication (NFR-011), no tracing or metrics (NFR-007).

**Scale/Scope**: about 100 NASDAQ-100 tickers, 100 units each; 10 seeded investors plus those created on demand; on-demand, per-portfolio operations (a batch mode is a future extension reusing the same ports).

No `NEEDS CLARIFICATION` remains: every open technical point is resolved in research R1–R15.

## Constitution Check

*GATE: must pass before Phase 0 research; re-checked after Phase 1 design.*

| Principle | Pre-research | Post-design | Evidence |
|---|---|---|---|
| **I. Requirements traceability** | PASS | PASS | The spec maps every FR/NFR to stories, and this plan and every artifact cite IDs. Clarified behavior was added to `INITIAL_REQUIREMENTS.md` before planning. The R14 decision (422 for a ticker without history) was added to FR-006 and FR-007 before implementation. The README and Javadoc cover the two deliberate deviations (R15). |
| **II. Bounded contexts and hexagonal architecture** | PASS | PASS | Four contexts follow the `architecture.md` template. Cross-context calls go only through `ports/in` from `infrastructure/acl` and follow the allowed directions ([contracts/ports.md](./contracts/ports.md)). Seeding is in `entrypoints/jobs` and uses ports only. ArchUnit enforces all of it (R13). |
| **III. Pure domain and exact money** | PASS | PASS | Domain is pure JDK with no locks or logging (R12). `Amounts` handles truncation and 10-decimal division. `RebalanceCalculator` is a domain service. `Stock` and `Holding` naming is used throughout ([data-model.md](./data-model.md)). |
| **IV. Thread safety (non-negotiable)** | PASS | PASS | Account lock, then the per-key `compute` of Accounts or Market Data, with no reverse edge. Prices are fetched outside the lock. Repositories store copies. The buy and sell sequences match `architecture.md` (R7). Parallelism only in `marketdata.infrastructure` (R5), enforced by ArchUnit. Every mandatory concurrency test of `testing.md` is planned, with timeouts. |
| **V. Configuration over hardcoding** | PASS | PASS | Every NFR-009 value, plus the clarified starting-price range and minimum close, is bound to validated records and reaches use cases through settings ports. Invalid values fail at startup, including the cross-context seeding rule ([contracts/configuration.md](./contracts/configuration.md)). |
| **VI. Verified by tests** | PASS | PASS | Unit, slice, ArchUnit and e2e layers, plus the mandatory cases (R13). `./mvnw verify` with merged JaCoCo ≥ 80% is the gate ([quickstart.md](./quickstart.md)). |
| Technical and documentation constraints | PASS | PASS | No new dependency. The API follows `api.md` ([contracts/openapi.yaml](./contracts/openapi.yaml)). C4 Mermaid diagrams are in `docs/diagrams/` (R15). English only. Nothing out of scope is added. |
| Protected files | PASS | PASS | No `CLAUDE.md` or `.claude/rules/` file is created or changed. The agent-context update script is not run. |

**Gate result**: PASS. No violation, so Complexity Tracking is empty.

## Project Structure

### Documentation (this feature)

```text
specs/001-portfolio-service-baseline/
├── spec.md
├── plan.md              # this file
├── research.md          # Phase 0
├── data-model.md        # Phase 1
├── quickstart.md        # Phase 1
├── contracts/
│   ├── openapi.yaml     # REST API (api.md)
│   ├── ports.md         # inbound ports between contexts
│   └── configuration.md # application.yaml prefixes, bindings, validation
├── checklists/requirements.md
└── tasks.md             # Phase 2 (/speckit-tasks, not created here)
```

### Source Code (repository root)

Base package `com.challenge.fintual` (existing: `FintualApplicationStarter`, `shared/domain/annotations/UseCase`, `FintualApplicationStarterIT`). Each context follows the `architecture.md` template; only the main classes are listed.

```text
src/main/java/com/challenge/fintual/
├── FintualApplicationStarter.java                      # existing; @UseCase scan
├── shared/
│   ├── domain/            Amounts, Tickers, annotations/UseCase, exceptions/{DomainException, NotFoundException}
│   └── infrastructure/    config/{SimulationProperties, ClockConfig}, web/ApiVersioningConfig (if needed, R1)
├── marketdata/                                          # US1 — FR-006, FR-008, FR-009, FR-010, NFR-002/003/010
│   ├── domain/            Stock, StockAvailability, PriceHistory, DailyClose, VariationBand, CurrentPrice,
│   │                      exceptions/{UnknownStockException, PriceUnavailableException}
│   ├── application/
│   │   ├── ports/in/      GetCurrentPricesPort, GetLastClosePricesPort, ReserveUnitsPort, ReturnUnitsPort,
│   │   │                  GetStockAvailabilityPort, FindStocksPort, ListStocksPort (+ Query/Command/result records)
│   │   ├── ports/out/     StockCatalogRepository, StockAvailabilityRepository, CurrentPriceProvider,
│   │   │                  LastClosePriceProvider, PriceVariationSource, PriceHistorySource
│   │   └── usecases/      one *UseCase per inbound port
│   └── infrastructure/
│       ├── persistence/   ClasspathStockCatalogRepository, InMemoryStockAvailabilityRepository
│       ├── pricing/       SimulatedCurrentPriceProvider, CachedLastClosePriceProvider, RandomPriceVariationSource,
│       │                  LruPriceHistoryCache, JsonFilePriceHistorySource, PriceHistoryGenerator, LatencySimulator,
│       │                  MarketDataExecutorConfig (virtual threads)
│       └── config/        MarketDataProperties, MarketDataSettingsAdapter
├── accounts/                                            # US2 — FR-002, FR-012
│   ├── domain/            Account, Deposit, exceptions/{InsufficientFundsException, InvalidAmountException,
│   │                      AccountAlreadyExistsException, AccountNotFoundException}
│   ├── application/       ports/in/{OpenAccountPort, DepositPort, GetBalancePort, DecreaseBalancePort,
│   │                      IncreaseBalancePort}, ports/out/{AccountRepository, DepositRepository}, usecases/
│   └── infrastructure/    persistence/{InMemoryAccountRepository, InMemoryDepositRepository}
├── investors/                                           # US2 — FR-001
│   ├── domain/            Investor, exceptions/InvalidInvestorException
│   ├── application/       ports/in/CreateInvestorPort, ports/out/{InvestorRepository, AccountOpener, PortfolioCreator},
│   │                      usecases/CreateInvestorUseCase
│   └── infrastructure/    persistence/InMemoryInvestorRepository,
│                          acl/{AccountsAccountOpener, PortfolioManagementPortfolioCreator}
├── portfoliomanagement/                                 # US2 view, US3 orders, US4 allocation + rebalance, US5 seed
│   ├── domain/            Portfolio, Holding, TargetAllocation, Order, RebalanceReport, RebalanceSuggestion,
│   │                      RebalanceCalculator (domain service), exceptions/{InsufficientHoldingsException,
│   │                      InvalidAllocationException, AllocationNotDefinedException, UnknownStockException,
│   │                      InvalidOrderException, InsufficientUnitsException, PortfolioNotFoundException}
│   ├── application/
│   │   ├── ports/in/      CreatePortfolioPort, GetPortfolioPort, BuyStocksPort, SellStocksPort, SetAllocationPort,
│   │   │                  GetRebalancePort, SeedHoldingsPort
│   │   ├── ports/out/     PortfolioRepository, AccountLocks, AccountBalances, CurrentPriceProvider,
│   │   │                  LastClosePriceProvider, StockUnits, StockCatalog, RebalanceSettings
│   │   └── usecases/      one *UseCase per inbound port
│   └── infrastructure/
│       ├── persistence/   InMemoryPortfolioRepository
│       ├── concurrency/   ReentrantLockAccountLocks
│       ├── acl/           AccountsAccountBalances, MarketDataCurrentPriceProvider, MarketDataLastClosePriceProvider,
│       │                  MarketDataStockUnits, MarketDataStockCatalog
│       └── config/        PortfolioProperties, PortfolioRebalanceSettings
└── entrypoints/
    ├── api/               ApiExceptionHandler (@RestControllerAdvice), InvalidRequestException, RequestChecks
    │   ├── investors/     InvestorPostController, dto/
    │   ├── accounts/      DepositPostController, dto/
    │   └── portfoliomanagement/ PortfolioGetController, OrderPostController, AllocationPutController,
    │                      RebalanceGetController, dto/
    └── jobs/              StartupDataSeeder, config/SeedingProperties

src/main/resources/
├── application.yaml                  # all NFR-009 keys + spring.mvc.apiversion (contracts/configuration.md)
└── marketdata/nasdaq-100.txt         # stock catalog

src/test/java/com/challenge/fintual/
├── <context>/...                     # unit tests mirroring packages (domain, use cases, adapters, concurrency)
├── entrypoints/api/...               # @WebMvcTest controller slices
├── architecture/                     # ArchUnit rules (testing.md)
├── e2e/<context>/                    # Cucumber step definitions; CucumberIT runner; e2e test beans
├── FintualApplicationStarterIT.java  # existing
└── ...ConfigurationValidationTest    # startup failures per invalid value
src/test/resources/
├── application-e2e.yaml
├── marketdata/price-history-e2e.json
└── features/{marketdata,accounts,investors,portfoliomanagement,seeding}/*.feature

docs/diagrams/                        # C4 Mermaid: context, container, components per context, dynamic buy & rebalance
docs/traceability.md                  # FR/NFR/SC → test classes and features (SC-009, T114)
README.md                             # run, endpoints, the two deliberate deviations
```

**Structure Decision**: a single Maven module, packaged by bounded context with hexagonal layers, exactly as `.claude/CLAUDE.md` and `architecture.md` prescribe. Portfolio Management's outbound ports for Market Data and Accounts are named by role, and their `acl/` adapters call those contexts' inbound ports. Delivery order follows the spec priorities: US1 → US2 → US3 → US4 → US5. Each story ships with its tests, its e2e feature and its diagram updates.

## Delivery Phases (input for `/speckit-tasks`)

| Phase | Scope | Exit check |
|---|---|---|
| 0. Foundation | `shared/domain` (`Amounts`, exceptions, `Tickers`), `SimulationProperties`, `Clock`, API versioning, `ApiExceptionHandler`, ArchUnit suite, `CucumberIT` + `e2e` profile skeleton, `application.yaml` with every key | `./mvnw test` green; ArchUnit rules active |
| 1. US1 Market Data (P1) | catalog, availability, history generation and source, LRU cache, current and last-close providers, inbound ports | mandatory cache, band and units-concurrency tests; `features/marketdata` |
| 2. US2 Investors, accounts, view, deposits (P2) | `accounts`, `investors`, `CreatePortfolio`/`GetPortfolio`, controllers | deposit validations and concurrency; `features/investors`, `features/accounts` |
| 3. US3 Orders (P3) | `BuyStocks`/`SellStocks`, `AccountLocks`, ACLs, `OrderPostController` | the FILL_OR_KILL/IMMEDIATE_OR_CANCEL matrix and every money and units concurrency case with timeouts; e2e deposit → buy → view |
| 4. US4 Allocation and rebalance (P4) | `TargetAllocation`, `SetAllocation`, `RebalanceCalculator`, `GetRebalance`, controllers | every FR-007 edge case and threshold; rebalance leaves state unchanged |
| 5. US5 Seeding (P5) | `SeedHoldings`, `StartupDataSeeder`, `SeedingProperties` | feasibility failure; repeatable with a seed |
| 6. Polish | C4 diagrams, README, OpenAPI annotations, coverage | `./mvnw verify` ≥ 80%; docs current |

## Points for the user (not blocking)

- **R4**: truncating the current price to cents can make the observed drop slightly larger than the drawn variation (≤ 0.02 points for prices ≥ 50.00). The rebalance uses the observed drop, as FR-007 defines it.
- **SC-007**: repeatability is compared on tickers, quantities, balances and allocations; ids are random UUIDs.

## Complexity Tracking

No constitution violations; nothing to justify.
