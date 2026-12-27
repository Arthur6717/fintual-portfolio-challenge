# Dynamic - Rebalance report: parallel price calls, read-only

How the rebalance report (FR-007) is built. It is a read-only simulation: it takes no lock, saves nothing and never buys or sells. The tolerance band and the price-drop levels come from `RebalanceSettings` (NFR-009).

```mermaid
sequenceDiagram
    autonumber
    actor C as Investor
    participant API as RebalanceGetController
    participant UC as GetRebalanceUseCase
    participant PR as PortfolioRepository<br/>(in memory)
    participant ACL as MarketData price ACLs<br/>(Current / LastClose)
    participant SIM as SimulatedCurrentPriceProvider<br/>(marketdata)
    participant CACHE as LruPriceHistoryCache<br/>(marketdata)
    participant SRC as JsonFilePriceHistorySource<br/>(marketdata)
    participant CALC as RebalanceCalculator<br/>(domain service)
    C->>API: GET /api/v1/portfolios/{id}/rebalance
    API->>UC: getRebalance(GetRebalanceQuery)
    UC->>PR: findById(portfolioId)
    PR-->>UC: snapshot copy, or 404
    UC->>UC: requireAllocation() (422 when none is set, FR-011)
    Note over UC: no holdings: empty report, invested value 0.00 (GOVT never counts)
    UC->>UC: tickers = held + allocation
    UC->>ACL: currentPrices(tickers): one batch call (GetCurrentPricesPort)
    ACL->>SIM: currentPrices(tickers)
    par for each ticker, on a virtual thread
        SIM->>SIM: simulated price API latency, 100 to 1000 ms
    and at the same time
        SIM->>CACHE: get(ticker)
        opt cache miss: one shared future per ticker
            CACHE->>SRC: load(ticker)
            SRC-->>CACHE: price history (100 to 1000 ms read)
        end
        CACHE-->>SIM: history (last close)
    end
    SIM->>SIM: price = last close + fresh variation, truncated
    SIM-->>ACL: prices for every ticker
    ACL-->>UC: current prices
    UC->>ACL: lastCloses(tickers): one batch call (GetLastClosePricesPort)
    ACL->>CACHE: get(ticker) for each ticker, in parallel
    CACHE-->>ACL: cache hits (warmed by the current-price call)
    ACL-->>UC: last closes
    UC->>CALC: calculate(holdings, weights, prices, lastCloses, thresholds)
    CALC-->>UC: RebalanceReport: SELL first, then BUY, HOLD, REVIEW
    UC-->>API: RebalanceView
    API-->>C: 200 OK, RebalanceResponse
```

- **One price per ticker**: current prices are requested once, for the held tickers plus the allocation's, and that same price is used for the invested value, the differences, the share quantities and the drop (FR-007).
- **Parallel inside Market Data only**: each ticker's simulated API latency and history read run at the same time on virtual threads, so a cold rebalance of up to 6 tickers costs about one slow call, not six (SC-002). Portfolio Management sees two synchronous batch calls.
- **Cache**: the current-price call loads any missing history once per ticker; the last-close call that follows is then served from the cache (NFR-010).
- **Read-only**: the portfolio is a snapshot copy, so a concurrent order or allocation change cannot leave the report half-updated; `GET /api/v1/portfolios/{id}` is identical before and after (SC-006).
- `GOVT` is never part of the allocation or of the invested value (FR-007).

An editable draw.io version of this diagram is in [`dynamic-rebalance.drawio`](../drawio/dynamic-rebalance.drawio).
