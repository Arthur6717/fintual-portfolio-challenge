# C4 Level 3 - Components: marketdata

Market Data owns everything shared by all investors: the stock catalog (NASDAQ-100), current prices, last closes, the units available per stock and the daily closing price history with its LRU cache (FR-006, FR-008, FR-009, FR-010, NFR-010). It knows nothing about investors, portfolios or allocations, and it never calls another context.

```mermaid
C4Component
title C4 Level 3 - Components: marketdata

Component_Ext(pmAcl, "portfoliomanagement ACL adapters", "portfoliomanagement.infrastructure.acl", "MarketDataCurrentPriceProvider, MarketDataLastClosePriceProvider, MarketDataStockUnits, MarketDataStockCatalog.")
Component_Ext(seeder, "StartupDataSeeder", "entrypoints/jobs", "Lists the catalog and checks unit feasibility before seeding (NFR-008).")
Container_Boundary(md, "marketdata (bounded context)") {
    Component(priceUc, "Price use cases", "@UseCase, GetCurrentPricesPort, GetLastClosePricesPort", "GetCurrentPricesUseCase (FR-006) and GetLastClosePricesUseCase (FR-009): batch requests, unknown tickers rejected.")
    Component(unitsUc, "Units use cases", "@UseCase, Reserve/ReturnUnitsPort, GetStockAvailabilityPort", "ReserveUnitsUseCase, ReturnUnitsUseCase, GetStockAvailabilityUseCase: units available per stock (FR-010).")
    Component(catalogUc, "Catalog use cases", "@UseCase, FindStocksPort, ListStocksPort", "FindStocksUseCase and ListStocksUseCase (FR-008).")
    Component(domain, "Domain model", "marketdata.domain", "Stock, StockAvailability, PriceHistory, DailyClose, VariationBand, CurrentPrice. Pure Java.")
    Component(current, "SimulatedCurrentPriceProvider", "pricing, implements CurrentPriceProvider", "Per ticker, in parallel: simulated API latency combined with the history read, then a fresh variation. Never cached.")
    Component(lastClose, "CachedLastClosePriceProvider", "pricing, implements LastClosePriceProvider", "Last close per ticker from the cache, in parallel.")
    Component(variation, "RandomPriceVariationSource", "pricing, implements PriceVariationSource", "Draws a band by probability, then a value within it, up or down (FR-006).")
    ComponentDb(availability, "InMemoryStockAvailabilityRepository", "implements StockAvailabilityRepository", "Units per ticker, changed atomically with ConcurrentHashMap.compute.")
    Component(cache, "LruPriceHistoryCache", "pricing, capacity 50", "LinkedHashMap(accessOrder = true) behind one ReentrantLock, a future per ticker, so a miss loads once (NFR-010).")
    Component(executor, "MarketDataExecutorConfig", "pricing, ExecutorService", "Executors.newVirtualThreadPerTaskExecutor() for every parallel lookup (NFR-003).")
    Component(latency, "LatencySimulator", "pricing", "Sleeps a random 100 to 1000 ms.")
    ComponentDb(catalogRepo, "ClasspathStockCatalogRepository", "implements StockCatalogRepository", "NASDAQ-100 tickers from marketdata/nasdaq-100.txt.")
    Component(source, "JsonFilePriceHistorySource", "pricing, implements PriceHistorySource", "Generates the file at startup (PriceHistoryGenerator) and reads one ticker per call, with simulated latency.")
}
ContainerDb_Ext(file, "Price history file", "JSON", "JSON, regenerated on every start (NFR-002).")

Rel(pmAcl, priceUc, "current prices, last closes", "ports/in")
Rel(pmAcl, unitsUc, "availability, reserve, return", "ports/in")
Rel(pmAcl, catalogUc, "find stocks", "ports/in")
Rel(seeder, catalogUc, "list stocks", "ListStocksPort")
Rel(seeder, unitsUc, "availability", "GetStockAvailabilityPort")
Rel(priceUc, current, "currentPrices(tickers)", "CurrentPriceProvider")
Rel(priceUc, lastClose, "lastCloses(tickers)", "LastClosePriceProvider")
Rel(priceUc, catalogRepo, "unknownOf", "StockCatalogRepository")
Rel(unitsUc, availability, "update(ticker, change)", "StockAvailabilityRepository")
Rel(unitsUc, domain, "StockAvailability.reserve / give back")
Rel(catalogUc, catalogRepo, "tickers", "StockCatalogRepository")
Rel(current, cache, "get(ticker)")
Rel(current, variation, "variationFor(ticker)", "PriceVariationSource")
Rel(current, latency, "simulate")
Rel(current, executor, "runAsync")
Rel(lastClose, cache, "get(ticker)")
Rel(cache, executor, "load on a miss")
Rel(cache, source, "load(ticker)", "PriceHistorySource")
Rel(source, latency, "simulate")
Rel(source, file, "writes at startup, reads per ticker", "Jackson")

UpdateLayoutConfig($c4ShapeInRow="4", $c4BoundaryInRow="1")
```

- Parallelism lives only here, behind the adapters (`CompletableFuture` on virtual threads): for a cold ticker the price latency and the history read run at the same time, so N tickers cost about the slowest one (NFR-003, SC-001). Callers see a synchronous map. ArchUnit keeps `CompletableFuture`, `ExecutorService` and `Executors` out of every other package.
- The cache lock guards only map operations. A miss stores a per-ticker future and loads outside the lock, so misses for different tickers load in parallel and concurrent misses for one ticker share one load; a failed load is removed, never cached (NFR-010, SC-003).
- Current prices are never cached: each request pays the simulated latency and draws a new variation.

An editable draw.io version of this diagram is in [`c4-3-components-marketdata.drawio`](../drawio/c4-3-components-marketdata.drawio).
