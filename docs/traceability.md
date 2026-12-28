# Requirements traceability

Maps every functional requirement (FR), non-functional requirement (NFR) and success criterion (SC) to the automated tests that verify it (SC-009). Requirements are defined in [`INITIAL_REQUIREMENTS.md`](../INITIAL_REQUIREMENTS.md); success criteria in [`specs/001-portfolio-service-baseline/spec.md`](../specs/001-portfolio-service-baseline/spec.md).

- Unit and ArchUnit tests are under `src/test/java/com/challenge/fintual/`, mirroring the production packages. They run with `./mvnw test`.
- E2E features are under `src/test/resources/features/`, with their steps in `com.challenge.fintual.e2e.<context>`. They run against the whole application (`e2e` profile) with `./mvnw verify`.
- The Javadoc of each use case, domain class and domain service cites the IDs it implements.

## Functional requirements

| ID | Requirement | Unit tests | E2E features |
|---|---|---|---|
| FR-001 | Investors (create with name and initial balance; returns the three ids) | `InvestorTest`, `CreateInvestorUseCaseTest`, `InvestorPostControllerTest` | `investors/create_investor.feature` |
| FR-002 | One account per investor, holding its balance | `AccountTest`, `OpenAccountUseCaseTest`, `InMemoryAccountRepositoryTest` | `investors/create_investor.feature` |
| FR-003 | One portfolio per account; holdings by ticker; buy, sell and view endpoints | `PortfolioTest`, `CreatePortfolioUseCaseTest`, `GetPortfolioUseCaseTest`, `PortfolioViewTest`, `PortfolioGetControllerTest`, `OrderPostControllerTest`, `InMemoryPortfolioRepositoryTest` | `investors/create_investor.feature`, `portfoliomanagement/orders.feature` |
| FR-004 | Buy orders: funds check, FILL_OR_KILL and IMMEDIATE_OR_CANCEL, `GOVT` balance | `OrderTest`, `BuyStocksUseCaseTest`, `SellStocksUseCaseTest`, `OrdersConcurrencyTest`, `OrderPostControllerTest`, `DecreaseBalanceUseCaseTest`, `IncreaseBalanceUseCaseTest` | `portfoliomanagement/orders.feature` |
| FR-005 | `BigDecimal`, 2 decimals, truncated; whole shares | `AmountsTest`, `OrderTest`, `BuyStocksUseCaseTest`, `AccountTest`, `RebalanceCalculatorTest`, `RequestChecksTest` | `accounts/deposits.feature`, `portfoliomanagement/orders.feature` |
| FR-006 | Current Price: batch, weighted variation bands, 422 without history | `CurrentPriceTest`, `RandomPriceVariationSourceTest`, `SimulatedCurrentPriceProviderTest`, `GetCurrentPricesUseCaseTest` | `marketdata/market_data.feature` |
| FR-007 | Read-only rebalance: invested value, tolerance band, whole shares, drop levels, sells first, every edge case | `RebalanceCalculatorTest`, `GetRebalanceUseCaseTest`, `RebalanceGetControllerTest`, `PortfolioPropertiesTest` | `portfoliomanagement/rebalance.feature` |
| FR-008 | Market Data: catalog, prices, units and history, separate from Portfolio | `ClasspathStockCatalogRepositoryTest`, `FindStocksUseCaseTest`, `ListStocksUseCaseTest`, `ArchitectureTest` (`contextsFollowAllowedDirections`, `marketInstrumentsAreStocks`) | `marketdata/market_data.feature` |
| FR-009 | Last Close Price: batch, through the cache | `PriceHistoryTest`, `CachedLastClosePriceProviderTest`, `GetLastClosePricesUseCaseTest` | `marketdata/market_data.feature` |
| FR-010 | Units available per stock, taken by buys and seeding, returned by sells | `StockAvailabilityTest`, `InMemoryStockAvailabilityRepositoryTest`, `ReserveUnitsUseCaseTest`, `ReturnUnitsUseCaseTest`, `GetStockAvailabilityUseCaseTest`, `BuyStocksUseCaseTest`, `SellStocksUseCaseTest`, `SeedHoldingsUseCaseTest`, `OrdersConcurrencyTest` | `marketdata/market_data.feature`, `portfoliomanagement/orders.feature`, `seeding/seeding.feature` |
| FR-011 | Target allocation: weights > 0, 2 decimals, add up to 100, catalog tickers, never `GOVT`; rebalance without one rejected | `TargetAllocationTest`, `SetAllocationUseCaseTest`, `AllocationPutControllerTest`, `GetRebalanceUseCaseTest`, `RebalanceGetControllerTest` | `portfoliomanagement/allocation.feature`, `portfoliomanagement/rebalance.feature` |
| FR-012 | Deposits: > 0, at most 2 decimals (never truncated), record kept, unknown account rejected | `DepositTest`, `AccountTest`, `DepositUseCaseTest`, `DepositConcurrencyTest`, `DepositPostControllerTest`, `RequestChecksTest` | `accounts/deposits.feature` |
| FR-013 | Investor listing: every investor (seeded and created) with its three ids, ordered by name (case and accents ignored), then id as text; empty when none | `ListInvestorsUseCaseTest`, `InMemoryInvestorRepositoryTest`, `InvestorGetControllerTest` | `investors/list_investors.feature` |

## Non-functional requirements

| ID | Requirement | Unit / ArchUnit tests | E2E features |
|---|---|---|---|
| NFR-001 | In-memory persistence | `InMemoryAccountRepositoryTest`, `InMemoryPortfolioRepositoryTest`, `InMemoryStockAvailabilityRepositoryTest`, `InMemoryInvestorRepositoryTest` | all features (run against the in-memory stores) |
| NFR-002 | Price history: JSON file generated at startup, -7% to +7% per day, starting price, minimum close, read latency | `PriceHistoryGeneratorTest`, `JsonFilePriceHistorySourceTest`, `PriceHistoryTest`, `MarketDataPropertiesTest` | `marketdata/market_data.feature` |
| NFR-003 | Parallel price retrieval inside Market Data; thread-safe money and units | `SimulatedCurrentPriceProviderTest`, `CachedLastClosePriceProviderTest`, `LruPriceHistoryCacheTest`, `OrdersConcurrencyTest`, `DepositConcurrencyTest`, `InMemoryAccountRepositoryTest`, `InMemoryStockAvailabilityRepositoryTest`, `InMemoryInvestorRepositoryTest` (concurrent creations and listings), `ReentrantLockAccountLocksTest`, `RebalancePerformanceTest`, `ArchitectureTest` (`parallelExecutionOnlyInMarketDataInfrastructure`) | — |
| NFR-004 | Naming: `Stock` (Market Data) and `Holding` (Portfolio) | `ArchitectureTest` (`sharesAreAlwaysNamedStocks`, `portfolioPositionsAreHoldings`, `marketInstrumentsAreStocks`) | `portfoliomanagement/orders.feature` (holdings in the portfolio view) |
| NFR-005 | C4 documentation in Mermaid under `docs/` | `DocumentationTest` | — |
| NFR-006 | Unit, e2e and ArchUnit tests; coverage ≥ 80% | every test; `ArchitectureTest`; `CucumberIT`; the JaCoCo `check` goal in `./mvnw verify` | all features |
| NFR-007 | SLF4J logs; no tracing or metrics | `LoggingTest` | — |
| NFR-008 | Startup data seeding | `StartupDataSeederTest`, `SeedHoldingsUseCaseTest`, `SeedingPropertiesTest`, `FintualApplicationStarterIT` | `seeding/seeding.feature` |
| NFR-009 | Configuration in `application.yaml`; invalid values fail at startup | `PortfolioPropertiesTest`, `MarketDataPropertiesTest`, `SeedingPropertiesTest`, `SimulationPropertiesTest`, `StartupDataSeederTest` | the `e2e` profile (`application-e2e.yaml`) |
| NFR-010 | LRU price history cache: hit, miss, eviction, access order, one load per ticker | `LruPriceHistoryCacheTest`, `CachedLastClosePriceProviderTest`, `SimulatedCurrentPriceProviderTest`, `RebalancePerformanceTest` | `marketdata/market_data.feature` |
| NFR-011 | No authentication or authorization; public endpoints | `InvestorPostControllerTest`, `InvestorGetControllerTest`, `DepositPostControllerTest`, `PortfolioGetControllerTest`, `OrderPostControllerTest`, `AllocationPutControllerTest`, `RebalanceGetControllerTest` (no credentials sent) | all features (every request is sent without credentials) |

## Success criteria

| ID | Criterion | Verified by |
|---|---|---|
| SC-001 | ≤ 10 tickers' current prices within the max latency + 20% | `SimulatedCurrentPriceProviderTest` |
| SC-002 | Rebalance of ≤ 6 tickers within 2.5 s cold and 1.5 s warm | `RebalancePerformanceTest` |
| SC-003 | 50+ concurrent misses for one ticker load it exactly once | `LruPriceHistoryCacheTest` |
| SC-004 | Concurrent buys, sells and deposits match a sequential order; nothing negative, no unit oversold | `OrdersConcurrencyTest`, `DepositConcurrencyTest`, `InMemoryAccountRepositoryTest`, `InMemoryStockAvailabilityRepositoryTest` |
| SC-005 | Every returned amount has exactly 2 decimals and is truncated | `AmountsTest`, `AccountTest`, `OrderTest`, `RebalanceCalculatorTest`; e2e `JsonAmounts` checks on the amounts returned by deposits, orders, portfolio views, the rebalance and the seeded portfolios (`accounts/deposits.feature`, `investors/create_investor.feature`, `portfoliomanagement/*.feature`, `seeding/seeding.feature`) |
| SC-006 | Rebalance matches hand-computed results for every edge case and threshold; the view is unchanged | `RebalanceCalculatorTest`, `GetRebalanceUseCaseTest`; `portfoliomanagement/rebalance.feature` |
| SC-007 | Each invalid configuration fails startup; a valid one seeds 10 investors, identical with the same seed | `PortfolioPropertiesTest`, `MarketDataPropertiesTest`, `SeedingPropertiesTest`, `SimulationPropertiesTest`, `StartupDataSeederTest`; `seeding/seeding.feature` |
| SC-008 | Over 10,000 prices, each band within 2 points of its probability; no price ≤ 0 | `RandomPriceVariationSourceTest`, `CurrentPriceTest` |
| SC-009 | Every FR and NFR has a passing test; coverage ≥ 80%; every story's scenarios pass end to end | this table; the JaCoCo check of `./mvnw verify` (merged unit + e2e line coverage); `CucumberIT` |
| SC-010 | One log entry per order, deposit and rejection, with ids and ticker and quantity or amount; never a full request | `LoggingTest` |

### Spec 002 success criteria

Criteria of [`specs/002-investor-listing/spec.md`](../specs/002-investor-listing/spec.md). The letters are the scenarios of `investors/list_investors.feature`, in order.

| ID | Criterion | Verified by |
|---|---|---|
| 002/SC-001 | One request gives the ids of every seeded investor, account and portfolio; every listed portfolio opens with the listed account id | `investors/list_investors.feature` (a, d) |
| 002/SC-002 | Every existing investor is listed exactly once, seeded or created, with no missing field | `InMemoryInvestorRepositoryTest`, `investors/list_investors.feature` (a, b, c) |
| 002/SC-003 | Repeated requests return the same items in the same order (100 in a row) | `ListInvestorsUseCaseTest`, `investors/list_investors.feature` (e) |
| 002/SC-004 | With no investors the request succeeds with an empty list | `ListInvestorsUseCaseTest`, `InvestorGetControllerTest` |
| 002/SC-005 | The default listing returns in under 1 second | manual quickstart check 7 (`specs/002-investor-listing/quickstart.md`) |
