# 3. Per-account lock and atomic changes per context

Date: 2026-12-26

## Status

Accepted

## Context

Money and units must be fully thread-safe ([NFR-003](../../INITIAL_REQUIREMENTS.md), constitution Principle IV). A buy is a multi-step flow over two contexts: read the units available, check the balance, reserve the units, decrease the balance, add the holding. Two concurrent buys for the same investor could both pass the balance check and overspend. Units in Market Data are shared by every investor. The current price takes 100 to 1000 ms to obtain, so holding a lock while waiting for it would serialize everything for up to a second.

## Decision

- **One lock per investor account.** `ReentrantLockAccountLocks` (behind the `AccountLocks` outbound port) keeps a `ReentrantLock` per account id. Buy, sell, set-allocation, seed-holdings and the portfolio view run under it, covering load, change and save.
- **Prices are fetched before taking the lock**, so the slow call never runs inside a critical section.
- **Each context changes its own state atomically.** Accounts and Market Data update entries inside `ConcurrentHashMap.compute`, atomic per key. Reserving units is therefore all-or-nothing or up-to in one step, and a deposit increases the balance without the account lock.
- **Fixed lock order:** account lock first, then the other context's atomic `compute`. A `compute` never calls another context or map, so no cycle and no deadlock can form.
- **Stored entities are never mutated in place:** repositories return and store copies, so readers always see a consistent snapshot.

## Alternatives considered

- **A global lock:** correct but serializes every investor.
- **Optimistic versioning with retries:** more code and no gain for in-memory data.
- **Locks inside entities:** mixes concurrency into the domain, which must stay pure.
- **Locking the balance only:** does not cover the holdings and the units changed in the same flow.

## Consequences

- Different investors never wait for each other; only operations on the same account are serialized.
- A buy can use a price that is a few milliseconds old; the price is fixed for the whole order.
- Concurrency tests with an `ExecutorService` and a timeout check every money and units path, so a deadlock fails the build.

## References

- [INITIAL_REQUIREMENTS.md](../../INITIAL_REQUIREMENTS.md): FR-004, FR-010, FR-012, NFR-003
- [research.md, R7](../../specs/001-portfolio-service-baseline/research.md)
- [Dynamic diagram: buy order](../diagrams/mermaid/dynamic-buy-order.md)
