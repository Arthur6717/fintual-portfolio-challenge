# C4 Level 1 - System Context: Portfolio Management Service

The service is the portfolio management module of a personal investments app, exposed as a REST API with no UI. It is used on demand, one investor's portfolio per request; a batch run over N investors would reuse the same use cases.

```mermaid
C4Context
title C4 Level 1 - System Context: Portfolio Management Service

Person(investor, "Investor", "A user of the personal investments app. Through an API client or Swagger UI, creates an investor, deposits money, buys and sells stocks, sets a target allocation and asks for a rebalance report.")
System(service, "Portfolio Management Service", "REST API (/api/v1) for investors, accounts, portfolios, orders, target allocations and the read-only rebalance. All data in memory (NFR-001).")
System_Ext(priceApi, "Stock Price API (simulated)", "Current price of a NASDAQ-100 stock: the last close plus a random variation from weighted bands. 100 to 1000 ms per request (FR-006, NFR-003).")
System_Ext(history, "Price History Store (simulated)", "Three months of daily closes per NASDAQ-100 ticker, in a JSON file generated at startup. 100 to 1000 ms per read (NFR-002).")

Rel(investor, service, "Creates and lists investors, deposits, places orders, sets allocations, reads portfolios and rebalance reports", "JSON/HTTP")
Rel(service, priceApi, "Gets current prices, one request per ticker, in parallel", "simulated latency")
Rel(service, history, "Reads a ticker's daily closes on an LRU cache miss", "JSON file")

UpdateLayoutConfig($c4ShapeInRow="3", $c4BoundaryInRow="1")
```

- Both external systems are **simulated inside the service** today (`SimulatedCurrentPriceProvider`, `JsonFilePriceHistorySource`). They sit behind Market Data's outbound ports (`CurrentPriceProvider`, `PriceHistorySource`), so a real price API or history store can replace them without touching any use case.
- There is no authentication or authorization (NFR-011): every endpoint is public and ids are trusted.
- At startup the service also seeds 10 simulated investors with balances, holdings and allocations (NFR-008).

An editable draw.io version of this diagram is in [`c4-1-context.drawio`](../drawio/c4-1-context.drawio).
