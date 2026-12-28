# Contract: Inbound Ports (Investor Listing)

**Feature**: [spec.md](../spec.md) | **Plan**: [plan.md](../plan.md)

Adds one inbound port to the `investors` context. Every port of spec 001 stays as listed in [001 contracts/ports.md](../../001-portfolio-service-baseline/contracts/ports.md); the conventions there apply.

The HTTP contract of this feature is in the service-wide [openapi.yaml](../../001-portfolio-service-baseline/contracts/openapi.yaml) (`GET /api/v1/investors`, operation `listInvestors`, schemas `InvestorListResponse` and `InvestorSummaryResponse`), not in a copy here (research R8).

## Investors (`investors`)

| Port | Input → Output | Throws | Used by |
|---|---|---|---|
| `CreateInvestorPort` | unchanged (spec 001) | unchanged | entrypoints/api, entrypoints/jobs |
| `ListInvestorsPort` *(new)* | `ListInvestorsQuery()` → `InvestorList(investors: List<InvestorSummary(investorId: UUID, name: String, accountId: UUID, portfolioId: UUID)>)`, in the FR-013 order | — | entrypoints/api |

- `ListInvestorsPort` is a read: it never changes state and takes no lock (research R4).
- It needs no other context: the investors context already holds all four fields of each investor.

## Outbound port change

| Port | Change |
|---|---|
| `InvestorRepository` | adds `List<Investor> findAll()`: every investor once, no order (data-model.md) |

## Allowed cross-context calls

Unchanged from spec 001: `investors ──▶ accounts` (`OpenAccountPort`) and `investors ──▶ portfoliomanagement` (`CreatePortfolioPort`). The listing adds no call between contexts.
