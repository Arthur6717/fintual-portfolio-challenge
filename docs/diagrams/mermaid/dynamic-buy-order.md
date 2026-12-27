# Dynamic - Buy order: price before the lock, then one account lock

How a buy order (FR-004, FR-010) stays thread-safe without paying the price latency under a lock (NFR-003; research R7). A sell follows the same shape: price first, then under the account lock it removes the holding, saves, increases the `GOVT` balance and returns the units.

```mermaid
sequenceDiagram
    autonumber
    actor C as Investor
    participant API as OrderPostController
    participant UC as BuyStocksUseCase
    participant PR as PortfolioRepository<br/>(in memory)
    participant CAT as StockCatalog<br/>(ACL to Market Data)
    participant PRICE as CurrentPriceProvider<br/>(ACL to Market Data)
    participant LOCK as AccountLocks<br/>(ReentrantLock per account)
    participant UNITS as StockUnits<br/>(ACL to Market Data)
    participant BAL as AccountBalances<br/>(ACL to Accounts)
    C->>API: POST /api/v1/portfolios/{id}/orders (side BUY, type, ticker, quantity)
    API->>API: check the request by hand (400 if invalid)
    API->>UC: buyStocks(BuyStocksCommand)
    UC->>PR: findById(portfolioId)
    PR-->>UC: copy of the portfolio (its accountId), or 404
    UC->>CAT: unknownOf({ticker})
    CAT-->>UC: empty set, or 422 (unknown ticker or GOVT)
    UC->>PRICE: currentPrices({ticker})
    PRICE-->>UC: price (100 to 1000 ms, paid outside the lock)
    critical account lock held: AccountLocks.withLock(accountId)
        UC->>LOCK: lock(accountId)
        UC->>UNITS: available(ticker)
        UNITS-->>UC: units available
        UC->>UC: fillable = Order.fillableQuantity(type, requested, available)
        alt fillable is 0
            Note over UC: CANCELLED, nothing changes
        else fillable greater than 0
            UC->>BAL: balanceOf(accountId)
            BAL-->>UC: GOVT balance
            Note over UC,BAL: balance below fillable x price: InsufficientFundsException (422), nothing changes
            UC->>UNITS: reserve(ticker, fillable, ALL_OR_NOTHING or UP_TO)
            UNITS-->>UC: reserved (atomic compute per ticker in Market Data)
            Note over UC,UNITS: reserved is 0 (taken by another account meanwhile): CANCELLED
            UC->>BAL: decrease(accountId, reserved x price, truncated)
            BAL-->>UC: new balance (atomic compute per account, cannot fail under the lock)
            UC->>PR: findById, addStocks(ticker, reserved), save
        end
        UC->>LOCK: unlock(accountId)
    end
    UC-->>API: OrderResult FILLED, PARTIALLY_FILLED or CANCELLED (logged at INFO)
    API-->>C: 201 Created, OrderResponse
```

- **Lock order**: the investor's account lock first, then the short internal lock of Market Data (units) or Accounts (balance), each a single `ConcurrentHashMap.compute` that never calls another context. Every path takes them in this order, so no cycle and no deadlock is possible.
- **Price before the lock**: the current price (100 to 1000 ms) is fetched before `withLock`, so another order of the same account never waits for it. The price used is the one returned in the response.
- **Funds against the fillable quantity**: IMMEDIATE_OR_CANCEL checks the balance against `min(requested, available)`; if the balance cannot cover it the whole order is rejected, never reduced to what the funds would pay (FR-004).
- **Reserve, then pay**: once the units are reserved the balance decrease cannot fail (no other buy of the account can run, deposits only add). If it ever did, the units are returned before the error propagates.
- A deposit (FR-012) does not take the account lock: it only adds money, so it can never leave a buy without funds.

An editable draw.io version of this diagram is in [`dynamic-buy-order.drawio`](../drawio/dynamic-buy-order.drawio).
