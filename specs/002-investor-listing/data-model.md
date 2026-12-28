# Data Model: Investor Listing

**Feature**: [spec.md](./spec.md) | **Plan**: [plan.md](./plan.md) | **Research**: [research.md](./research.md)

The feature adds no entity and no state. It reads the existing `Investor` entity and returns read-only records.

## Entity read: `Investor` (`investors.domain`, unchanged)

Defined by spec 001 ([data-model.md](../001-portfolio-service-baseline/data-model.md), "Investor").

| Field | Type | Rule relevant here |
|---|---|---|
| `id` | `UUID` | Drawn at creation; never changes. The tie-break of the order compares its canonical text (`toString()`) (FR-013, R3). |
| `name` | `String` | Not blank and trimmed at creation (FR-001); not unique. The order compares it with the FR-013 collation (R3). |
| `accountId` | `UUID` | Set at creation, after the account exists (FR-002). |
| `portfolioId` | `UUID` | Set at creation, after the portfolio exists (FR-003). |

- Immutable, never removed or replaced, and saved only once all four fields exist. That is why a listing never has a partial item (R4).

## Inbound port records (`investors.application.ports.in`, new)

| Record | Fields | Notes |
|---|---|---|
| `ListInvestorsQuery` | none | Lists every investor. No filters or paging (FR-013). |
| `InvestorSummary` | `investorId: UUID`, `name: String`, `accountId: UUID`, `portfolioId: UUID` | One listed investor. No balance, holdings or prices (FR-013). All fields required (`Objects.requireNonNull`). |
| `InvestorList` | `investors: List<InvestorSummary>` | Already in the FR-013 order; copied with `List.copyOf` (like `StockList`). Empty when there are no investors. |

## Ordering rule (FR-013)

1. By `name`, compared with `Collator.getInstance(Locale.ROOT)` at `PRIMARY` strength: letter case and accents are ignored.
2. Then by `id.toString()`, compared as text (not `UUID.compareTo`).

| Names given | Listed order |
|---|---|
| "Carla", "Ana", "Bruno" | Ana, Bruno, Carla |
| "Zoe", "Álvaro", "Alberto", "Beatriz" | Alberto, Álvaro, Beatriz, Zoe |
| "ana" (id `f…`), "Ana" (id `0…`), "Bruno" | Ana (`0…`), ana (`f…`), Bruno |

## Outbound port change (`investors.application.ports.out.InvestorRepository`)

| Method | Change | Contract |
|---|---|---|
| `List<Investor> findAll()` | new | Every saved investor, once each, in no particular order. Never `null`; empty when none. Safe while investors are being saved (R4). |

## Response DTO (`entrypoints.api.investors.dto`, new)

| Record | JSON fields | Built from |
|---|---|---|
| `InvestorListResponse` | `investors` (array of `InvestorSummaryResponse`), required, empty when there are none | `InvestorListResponse.from(InvestorList)`, keeping the port's order. The controller returns it (R1). Pagination or a total can be added later as new fields beside `investors`. |
| `InvestorListResponse.InvestorSummaryResponse` (nested, like `PortfolioResponse.HoldingResponse`) | `investorId` (uuid), `name` (string), `accountId` (uuid), `portfolioId` (uuid), all required | `InvestorSummaryResponse.from(InvestorSummary)` |

Example body:

```json
{
  "investors": [
    { "investorId": "0f3a…", "name": "Ana", "accountId": "7a1e…", "portfolioId": "b5c4…" }
  ]
}
```
