# C4 Level 3 - Components: portfoliomanagement

Portfolio Management holds each investor's portfolio: holdings referred to by ticker, a target allocation, buy and sell orders, and the read-only rebalance (FR-003, FR-004, FR-007, FR-011). It reaches Accounts and Market Data only through their inbound ports, from adapters in `infrastructure/acl/` that implement its own outbound ports, named by role.

```mermaid
C4Component
title C4 Level 3 - Components: portfoliomanagement

Component_Ext(ctrls, "Portfolio controllers", "entrypoints/api", "PortfolioGetController, OrderPostController, AllocationPutController, RebalanceGetController under /api/v1/portfolios/{id}.")
Component_Ext(seeder, "StartupDataSeeder", "entrypoints/jobs", "Seeds holdings and allocations (NFR-008).")
Component_Ext(invAcl, "investors: PortfolioManagementPortfolioCreator", "investors.infrastructure.acl", "Creates the portfolio of a new account.")
Container_Boundary(pm, "portfoliomanagement (bounded context)") {
    Component(orders, "BuyStocksUseCase, SellStocksUseCase", "@UseCase, BuyStocksPort, SellStocksPort", "Orders under the account lock, price fetched before it, FILL_OR_KILL or IMMEDIATE_OR_CANCEL buys (FR-004, FR-010).")
    Component(rebalance, "GetRebalanceUseCase", "@UseCase, implements GetRebalancePort", "Read-only rebalance report: one current price and one last close per ticker, then RebalanceCalculator (FR-007).")
    Component(allocation, "SetAllocationUseCase", "@UseCase, implements SetAllocationPort", "Replaces the whole target allocation, weights add up to 100.00, known tickers, never GOVT (FR-011).")
    Component(seed, "SeedHoldingsUseCase", "@UseCase, implements SeedHoldingsPort", "Assigns seeded holdings and reserves their units, no price and no balance change (NFR-008).")
    Component(portfolio, "CreatePortfolioUseCase, GetPortfolioUseCase", "@UseCase, CreatePortfolioPort, GetPortfolioPort", "One portfolio per account (FR-003), the view returns holdings and the GOVT balance.")
    Component(domain, "Domain model", "portfoliomanagement.domain", "Portfolio, Holding (ticker and quantity only), TargetAllocation, Order, RebalanceReport and the RebalanceCalculator domain service. Pure Java.")
    Component(settings, "PortfolioRebalanceSettings", "config, implements RebalanceSettings", "Tolerance band and price-drop levels from application.yaml (NFR-009).")
    ComponentDb(repo, "InMemoryPortfolioRepository", "implements PortfolioRepository", "Portfolios by id and by account, stores and returns copies.")
    Component(locks, "ReentrantLockAccountLocks", "concurrency, implements AccountLocks", "One ReentrantLock per account id, around load, change and save (NFR-003).")
    Component(balances, "AccountsAccountBalances", "acl, implements AccountBalances", "Balance read, decrease and increase.")
    Component(prices, "MarketDataCurrentPriceProvider, MarketDataLastClosePriceProvider", "acl, CurrentPriceProvider, LastClosePriceProvider", "Batch current prices and last closes.")
    Component(units, "MarketDataStockUnits", "acl, implements StockUnits", "Units available, reserve (ALL_OR_NOTHING | UP_TO) and return.")
    Component(catalog, "MarketDataStockCatalog", "acl, implements StockCatalog", "Unknown tickers of a set (GOVT is never a stock).")
}
Component_Ext(accounts, "accounts", "ports/in", "GetBalancePort, DecreaseBalancePort, IncreaseBalancePort")
Component_Ext(marketdata, "marketdata", "ports/in", "GetCurrentPricesPort, GetLastClosePricesPort, GetStockAvailabilityPort, ReserveUnitsPort, ReturnUnitsPort, FindStocksPort")

Rel(ctrls, orders, "buyStocks / sellStocks")
Rel(ctrls, rebalance, "getRebalance")
Rel(ctrls, allocation, "setAllocation")
Rel(ctrls, portfolio, "getPortfolio")
Rel(seeder, seed, "seedHoldings")
Rel(seeder, allocation, "setAllocation")
Rel(invAcl, portfolio, "createPortfolio")
Rel(orders, locks, "withLock(accountId)")
Rel(orders, repo, "findById / save")
Rel(orders, balances, "balanceOf / decrease / increase")
Rel(orders, prices, "currentPrices({ticker})")
Rel(orders, units, "available / reserve / returnUnits")
Rel(orders, catalog, "unknownOf({ticker})")
Rel(rebalance, repo, "findById (snapshot)")
Rel(rebalance, prices, "currentPrices + lastCloses")
Rel(rebalance, settings, "thresholds()")
Rel(rebalance, domain, "RebalanceCalculator.calculate")
Rel(allocation, locks, "withLock")
Rel(allocation, catalog, "unknownOf")
Rel(allocation, repo, "save")
Rel(seed, locks, "withLock")
Rel(seed, units, "reserve ALL_OR_NOTHING")
Rel(seed, repo, "save")
Rel(portfolio, repo, "save / findById")
Rel(portfolio, balances, "balanceOf")
Rel(balances, accounts, "calls", "ports/in")
Rel(prices, marketdata, "calls", "ports/in")
Rel(units, marketdata, "calls", "ports/in")
Rel(catalog, marketdata, "calls", "ports/in")

UpdateLayoutConfig($c4ShapeInRow="5", $c4BoundaryInRow="1")
```

- **Holdings by ticker, not `Stock` objects.** Prices, units and history belong to Market Data and are shared by every investor; a portfolio keeps only `Holding(ticker, quantity)`.
- **The rebalance is a domain service** (`RebalanceCalculator`), not a `Portfolio` method: it needs prices that the portfolio does not own. `GetRebalanceUseCase` fetches them and passes them in as plain values.
- Lock order: the account lock of `ReentrantLockAccountLocks` first, then the short per-key `compute` inside Accounts or Market Data, which never call another context, so no deadlock can form. Prices are fetched before taking the lock (see [dynamic-buy-order.md](./dynamic-buy-order.md)).
- This context runs everything sequentially; parallelism exists only inside Market Data (NFR-003).

An editable draw.io version of this diagram is in [`c4-3-components-portfoliomanagement.drawio`](../drawio/c4-3-components-portfoliomanagement.drawio).
