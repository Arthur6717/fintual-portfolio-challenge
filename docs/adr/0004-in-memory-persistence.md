# 4. In-memory persistence

Date: 2026-12-26

## Status

Accepted

## Context

The requirements state that all data is persisted in memory only ([NFR-001](../../INITIAL_REQUIREMENTS.md)). The service is a challenge, run locally or in Docker, with data seeded at startup ([NFR-008](../../INITIAL_REQUIREMENTS.md)). Even so, the use cases should not depend on how data is stored, so a database can replace the memory later.

## Decision

- Every repository is an outbound port in `application/ports/out`, implemented by an in-memory adapter in `infrastructure/persistence`: `InMemoryInvestorRepository`, `InMemoryAccountRepository`, `InMemoryDepositRepository`, `InMemoryPortfolioRepository` and `InMemoryStockAvailabilityRepository`.
- The adapters keep entities in `ConcurrentHashMap`s and store and return copies, so no caller can change stored state without going through the repository ([ADR 0003](./0003-locking-for-money-and-units.md)).
- The stock catalog is a fixed classpath file (`marketdata/nasdaq-100.txt`), read by `ClasspathStockCatalogRepository`.
- `StartupDataSeeder` creates investors, holdings and allocations on every start, through the same inbound ports as the API.

## Alternatives considered

- **An embedded database such as H2:** closer to production, but adds a dependency and schema work that NFR-001 does not ask for.
- **Plain `HashMap`s:** not safe under concurrent requests.

## Consequences

- No setup is needed to run the service, and tests are fast.
- All data is lost on restart; only the seeded data comes back, with new ids.
- Moving to a database means writing new adapters and replacing the per-key `compute` with transactions or row locks; the use cases stay as they are.

## References

- [INITIAL_REQUIREMENTS.md](../../INITIAL_REQUIREMENTS.md): NFR-001, NFR-008
- [research.md, R7 and R11](../../specs/001-portfolio-service-baseline/research.md)
