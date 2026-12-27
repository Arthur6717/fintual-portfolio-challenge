# Contract: Inbound Ports

**Feature**: [spec.md](../spec.md) | **Plan**: [plan.md](../plan.md)

Inbound ports (`<context>/application/ports/in`) are each context's public interface: the only types other contexts' ACL adapters, `entrypoints/api` and `entrypoints/jobs` may use (`architecture.md`). They take and return records defined next to them, never domain entities. Naming: `<Action>Port` implemented by `<Action>UseCase`; `Command` for changes, `Query` for reads.

Records are shown as `Name(field: Type, ...)`. Exceptions listed are those the caller must expect: `NotFound` = a `NotFoundException` subclass (→ 404), others are `DomainException` subclasses (→ 422).

## Market Data (`marketdata`)

| Port | Input → Output | Throws | Used by |
|---|---|---|---|
| `GetCurrentPricesPort` | `GetCurrentPricesQuery(tickers: Set<String>)` → `CurrentPrices(prices: Map<String, BigDecimal>)` | `UnknownStockException`, `PriceUnavailableException` | portfoliomanagement (orders, rebalance) |
| `GetLastClosePricesPort` | `GetLastClosePricesQuery(tickers: Set<String>)` → `LastClosePrices(prices: Map<String, BigDecimal>)` — tickers without history are absent | `UnknownStockException` | portfoliomanagement (rebalance) |
| `ReserveUnitsPort` | `ReserveUnitsCommand(ticker, quantity: long, mode: ALL_OR_NOTHING \| UP_TO)` → `ReservedUnits(ticker, quantity: long)` (0 when nothing reserved) | `UnknownStockException` | portfoliomanagement (buy, seed) |
| `ReturnUnitsPort` | `ReturnUnitsCommand(ticker, quantity: long)` → `void` | `UnknownStockException` | portfoliomanagement (sell) |
| `GetStockAvailabilityPort` | `GetStockAvailabilityQuery(tickers: Set<String>)` → `StockAvailabilities(items: Map<String, Availability(available: long, max: long)>)` | `UnknownStockException` | portfoliomanagement (buy: fillable quantity), entrypoints/jobs (seeding feasibility), e2e |
| `FindStocksPort` | `FindStocksQuery(tickers: Set<String>)` → `FoundStocks(known: Set<String>, unknown: Set<String>)` | — | portfoliomanagement (allocation, orders) |
| `ListStocksPort` | `ListStocksQuery()` → `StockList(tickers: List<String>)` (sorted) | — | entrypoints/jobs (seeding) |

- Multi-ticker queries run their per-ticker lookups in parallel inside the adapter; callers see a synchronous result (NFR-003).
- Market Data never receives investor, account or portfolio ids (FR-008).

## Accounts (`accounts`)

| Port | Input → Output | Throws | Used by |
|---|---|---|---|
| `OpenAccountPort` | `OpenAccountCommand(investorId: UUID, initialBalance: BigDecimal)` → `OpenedAccount(accountId: UUID)` | `InvalidAmountException`, `AccountAlreadyExistsException` | investors |
| `DepositPort` | `DepositCommand(accountId: UUID, amount: BigDecimal)` → `DepositResult(depositId, accountId, amount, balance, timestamp)` | NotFound `AccountNotFoundException`, `InvalidAmountException` | entrypoints/api |
| `GetBalancePort` | `GetBalanceQuery(accountId: UUID)` → `Balance(accountId, amount: BigDecimal)` | NotFound `AccountNotFoundException` | portfoliomanagement (view, buy) |
| `DecreaseBalancePort` | `DecreaseBalanceCommand(accountId, amount)` → `Balance` | `InsufficientFundsException`, NotFound | portfoliomanagement (buy) |
| `IncreaseBalancePort` | `IncreaseBalanceCommand(accountId, amount)` → `Balance` | NotFound | portfoliomanagement (sell) |

- Each balance change is atomic inside Accounts; Accounts never calls another context.

## Portfolio Management (`portfoliomanagement`)

| Port | Input → Output | Throws | Used by |
|---|---|---|---|
| `CreatePortfolioPort` | `CreatePortfolioCommand(accountId: UUID)` → `CreatedPortfolio(portfolioId: UUID)` | — | investors |
| `GetPortfolioPort` | `GetPortfolioQuery(portfolioId)` → `PortfolioView(portfolioId, accountId, holdings: List<HoldingView(ticker, quantity)>, govtBalance)` | NotFound `PortfolioNotFoundException` | entrypoints/api |
| `BuyStocksPort` | `BuyStocksCommand(portfolioId, ticker, quantity: long, type: FILL_OR_KILL \| IMMEDIATE_OR_CANCEL)` → `OrderResult(...)` (see `OrderResponse`) | NotFound, `UnknownStockException`, `InsufficientFundsException`, `InvalidOrderException` | entrypoints/api |
| `SellStocksPort` | `SellStocksCommand(portfolioId, ticker, quantity: long)` → `OrderResult(...)` | NotFound, `UnknownStockException`, `InsufficientHoldingsException`, `InvalidOrderException` | entrypoints/api |
| `SetAllocationPort` | `SetAllocationCommand(portfolioId, weights: List<WeightEntry(ticker, weight)>)` → `AllocationView(portfolioId, weights)` | NotFound, `InvalidAllocationException`, `UnknownStockException` | entrypoints/api, entrypoints/jobs |
| `GetRebalancePort` | `GetRebalanceQuery(portfolioId)` → `RebalanceView(portfolioId, investedValue, suggestions: List<SuggestionView>)` | NotFound, `AllocationNotDefinedException`, `PriceUnavailableException` (propagated) | entrypoints/api |
| `SeedHoldingsPort` | `SeedHoldingsCommand(portfolioId, holdings: Map<String, Long>)` → `void` — reserves units ALL_OR_NOTHING, no price, no balance change | NotFound, `UnknownStockException`, `InsufficientUnitsException` (seeding only) | entrypoints/jobs |

- `GetRebalancePort` is the challenge's "rebalance method" as seen from the API (`domain.md`).
- Orders, allocation changes, seeding and the view take the investor's account lock (research R7); prices are fetched before it.

## Investors (`investors`)

| Port | Input → Output | Throws | Used by |
|---|---|---|---|
| `CreateInvestorPort` | `CreateInvestorCommand(name: String, initialBalance: BigDecimal)` → `CreatedInvestor(investorId, accountId, portfolioId)` | `InvalidInvestorException`, `InvalidAmountException` | entrypoints/api, entrypoints/jobs |

## Allowed cross-context calls (ACL adapters in `infrastructure/acl/`)

```text
investors ──▶ accounts            (OpenAccountPort)
investors ──▶ portfoliomanagement (CreatePortfolioPort)
portfoliomanagement ──▶ accounts  (GetBalancePort, DecreaseBalancePort, IncreaseBalancePort)
portfoliomanagement ──▶ marketdata (GetCurrentPricesPort, GetLastClosePricesPort, ReserveUnitsPort,
                                    ReturnUnitsPort, GetStockAvailabilityPort, FindStocksPort)
accounts ──▶ (none)    marketdata ──▶ (none)
```
