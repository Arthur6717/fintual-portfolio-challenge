# 2. Anti-corruption adapters between bounded contexts

Date: 2026-12-26

## Status

Accepted

## Context

Some operations span contexts. Creating an investor opens an account and creates a portfolio ([FR-001](../../INITIAL_REQUIREMENTS.md) to [FR-003](../../INITIAL_REQUIREMENTS.md)). A buy needs the current price and units from Market Data and the balance from Accounts ([FR-004](../../INITIAL_REQUIREMENTS.md)). A rebalance needs current prices and last closes ([FR-007](../../INITIAL_REQUIREMENTS.md)). If a context used another context's classes directly, their models would leak into each other and a change in one would break the other.

## Decision

- A context calls another only through the other context's **inbound ports**, and only from an adapter in its own `infrastructure/acl/` package.
- The caller defines what it needs as its own outbound port, in its own language. The adapter implements that port, calls the other context's inbound port and translates both ways. Examples:
  - `AccountsAccountOpener` and `PortfolioManagementPortfolioCreator` in `investors`;
  - `MarketDataCurrentPriceProvider`, `MarketDataLastClosePriceProvider`, `MarketDataStockCatalog`, `MarketDataStockUnits` and `AccountsAccountBalances` in `portfoliomanagement`.
- Translation example: `BuyStocksUseCase` turns an order type (`FILL_OR_KILL`, `IMMEDIATE_OR_CANCEL`) into a reservation mode of its own `StockUnits` port (`ALL_OR_NOTHING`, `UP_TO`). `MarketDataStockUnits` then maps it to Market Data's `ReserveUnitsCommand.Mode`, so Market Data never learns about order types or who reserves units.
- Allowed directions: `investors` → `accounts` and `portfoliomanagement`; `portfoliomanagement` → `accounts` and `marketdata`. There are no cycles, and ArchUnit enforces them.

## Alternatives considered

- **Direct calls to the other context's use cases or repositories**: less code, but it couples the models and allows cycles.
- **Domain events or a message bus**: decouples in time, but the flows here are synchronous (a buy needs the price now) and the challenge has no broker.
- **A shared model** of stocks and accounts: simplest, but every context would depend on every change.

## Consequences

- Each context can change its internals freely, as long as its inbound ports keep their contract.
- Splitting a context into its own service later only means replacing its ACL adapters with HTTP clients.
- Some mapping code and near-duplicate records on each side of a boundary.

## References

- [INITIAL_REQUIREMENTS.md](../../INITIAL_REQUIREMENTS.md): FR-001 to FR-004, FR-007, FR-008
- [README: Boundaries](../../README.md)
- [ADR 0001](./0001-bounded-contexts-and-hexagonal-layers.md)
