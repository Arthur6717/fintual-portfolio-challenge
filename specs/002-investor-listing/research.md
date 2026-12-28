# Research: Investor Listing

**Feature**: [spec.md](./spec.md) | **Plan**: [plan.md](./plan.md)

Decisions taken while planning FR-013. Each one gives the decision, why, and what else was considered. The user fixed the main structure in the `/speckit-plan` input: `ListInvestorsQuery` + `ListInvestorsPort`, `ListInvestorsUseCase`, `InvestorRepository.findAll`, and a separate `InvestorGetController` with its own response DTO.

## R1. Shape of the response

- **Decision** (chosen by the user after the first plan): the body is an object that wraps the list, `{ "investors": [...] }`. Each item is an `InvestorSummaryResponse` (`investorId`, `name`, `accountId`, `portfolioId`). With no investors the body is `{ "investors": [] }`.
- **Rationale**:
  - FR-013 rules out pagination and filters today, but they or a total may be needed later. In a wrapper they are new fields next to `investors`. A client that reads `investors` keeps working, so no new API version is needed (`api.md`, "Versioning").
  - A bare array can't take metadata without changing the body's type, which is a breaking change and would need a `v2` of the endpoint.
  - "An empty list" (FR-013, `api.md`) still holds: it is the `investors` field.
- **Alternatives considered**: a bare JSON array (the first plan's choice). It's simpler today, but rejected because any later metadata would need a new version.

## R2. Where the ordering lives

- **Decision**: `ListInvestorsUseCase` sorts what `InvestorRepository.findAll()` returns, using a comparator it builds for each call. The domain (`Investor`) does not change.
- **Rationale**: the order is a rule of this read (FR-013), not an invariant of an investor: an investor alone has no order. `ListStocksUseCase` already sorts the catalog in the same way (by ticker, in the use case). Keeping it in the use case keeps the repository a plain store, so a real database adapter can replace it later without having to reproduce the collation.
- **Alternatives considered**:
  - a `Comparator<Investor>` in the domain: possible, but it would be the only ordering helper in any domain package, for a single caller;
  - sorting in the repository (e.g. a `ConcurrentSkipListMap` keyed by name and id): rejected, it puts a business rule into storage and every adapter would need to copy it.

## R3. Name collation and id tie-break

- **Decision**: per call, `Collator collator = Collator.getInstance(Locale.ROOT)` with `collator.setStrength(Collator.PRIMARY)`. The order is `Comparator.comparing(Investor::name, collator).thenComparing(investor -> investor.id().toString())`.
- **Rationale**:
  - FR-013 names this collation. With `PRIMARY` strength, letter case and accents do not count: "ana" = "Ana" and "Alvaro" = "Álvaro". The order found was `[Alberto, Álvaro, ana, Ana, Beatriz, Bruno, Zoe]`, checked by a JDK 25 run during `/speckit-specify`.
  - The JDK's `RuleBasedCollator.compare` is `synchronized`, so one shared instance would make concurrent listings wait for each other. `Collator.getInstance` returns a new instance on each call, so each listing uses its own: nothing is shared and nothing is locked.
  - `UUID.toString()` is the canonical lowercase text with hyphens in fixed positions, so comparing it as text gives the same order as comparing the ids as unsigned 128-bit numbers. That is the order a client sees and can check (FR-013, clarification FR-013-B).
  - `UUID.compareTo` compares the two halves as signed `long`s, so an id starting with `8`–`f` would sort before one starting with `0`–`7`. Tests must include such a pair, so that using `compareTo` by mistake fails.
- **Alternatives considered**: `CollationKey`s computed once per investor, which is faster for large lists. Not needed for about ten investors (FR-013 gives the small data size as the reason there is no pagination). It can be added later without changing the order.

## R4. `InvestorRepository.findAll()` and concurrent creations

- **Decision**: `List<Investor> findAll()` on the existing port. The in-memory adapter returns `List.copyOf(investors.values())`, in no particular order, in O(n).
- **Rationale**:
  - `ConcurrentHashMap.values()` iterates in a weakly consistent way: it never fails during concurrent saves, and it returns each entry present when the iteration starts exactly once.
  - Investors are never removed or replaced, and `CreateInvestorUseCase` saves one only after its account and portfolio exist. So every listed item has all three ids, and an investor being created at the same moment either appears complete or not yet (spec, Edge Cases).
  - `Investor` is immutable, so no copies are needed (as the repository already documents).
  - No lock is needed: the listing reads no money or units (NFR-003).
- **Alternatives considered**:
  - a lock around saves and reads to get a strict point-in-time snapshot: nothing in FR-013 needs it, and it would make creations wait for listings;
  - returning a `Stream`: rejected, because a list is a simpler port contract and it is copied anyway.

## R5. Inbound port records

- **Decision**:
  - `ListInvestorsPort.listInvestors(ListInvestorsQuery)` returns `InvestorList(investors: List<InvestorSummary>)`.
  - `InvestorSummary(investorId, name, accountId, portfolioId)` is the item.
  - `ListInvestorsQuery()` is an empty record, like `ListStocksQuery()`.
- **Rationale**:
  - The naming follows `architecture.md` (`<Action>Port`, a `Query` for reads, records in `ports/in`, never domain entities).
  - The wrapper record copies its list, like `StockList`.
  - The empty query keeps the read under the `Query` convention (CQRS split in `api.md`) and leaves room for future filters without changing the method.
- **Alternatives considered**: returning `List<InvestorSummary>` directly. Rejected only so it matches `ListStocksPort` / `StockList`.

## R6. Controller, input and logging

- **Decision**:
  - `InvestorGetController` maps `GET /api/{version}/investors` with `version = "1"` to `listInvestors`. It has `@Tag(name = "Investors")` and an `@Operation` with `operationId = "listInvestors"`, and documents only a `200` response.
  - It has no input to check. Unknown query parameters (e.g. `?page=2`) are ignored by Spring MVC and do not change the result (spec, Edge Cases).
  - The use case logs one DEBUG line with the number of investors listed. It never logs names (NFR-007; names are personal data, as `CreateInvestorUseCase` already notes).
- **Rationale**:
  - The read can't be rejected: it has no path id and no body, so there is no 400, 404 or 422 to document.
  - `CLAUDE.md` asks for INFO lines only for orders, deposits and rejections, and this read has none of them.
  - A malformed or unsupported version is handled by the existing API versioning and exception handler, as for every endpoint.
- **Alternatives considered**: an INFO line per listing, rejected as noise outside the rule in `CLAUDE.md`.

## R7. Tests

- **Decision**:
  - **Unit**:
    - `InMemoryInvestorRepositoryTest` (new): empty, all saved, and a concurrent test where creations and listings run together. Every listed investor must be complete and listed once, within a timeout.
    - `ListInvestorsUseCaseTest` (Mockito): fields mapped; order by name; letter case and accents ignored; equal names ordered by id text, including a `0…`/`8…`/`f…` trio that `UUID.compareTo` would order differently; empty list.
  - **Slice**: `InvestorGetControllerTest` (`@WebMvcTest`): `200` with `investors` in the order the port returns; `{ "investors": [] }`; an unknown query parameter is ignored and the port still receives the empty query.
  - **E2E**: `features/investors/list_investors.feature`, with steps in `e2e/investors/InvestorListSteps`:
    - every seeded investor (from `StartupDataSeeder.seededInvestors()`) is listed with its three ids;
    - investors created in the scenario (accented and differently cased names) are listed with the ids their creation returned;
    - the whole list follows the FR-013 order;
    - every listed portfolio id opens its portfolio, with the same account id.
- **Rationale**:
  - The e2e application is shared by every scenario, and the `e2e` profile seeds 10 investors. The list therefore always holds the seeded investors plus those created by earlier scenarios, so the e2e checks inclusion and order, never exact counts.
  - The empty list cannot happen in e2e, so it is covered by the use case and slice tests.
  - The existing ArchUnit rules already cover the new classes (naming of `*UseCase` and `<Resource><Method>Controller`, entrypoints using only `ports/in`, no cycles), so no new rule is needed.
- **Alternatives considered**: an e2e profile with 0 seeded investors for the empty case. Rejected: it would need a second application context only for one assertion that the slice test already makes.

## R8. Documentation

- **Decision**: in this feature, update:
  - the service contract [`specs/001-portfolio-service-baseline/contracts/openapi.yaml`](../001-portfolio-service-baseline/contracts/openapi.yaml), with the new `get` and the `InvestorListResponse` and `InvestorSummaryResponse` schemas (already done in Phase 1);
  - the README endpoint table and its short `curl` session;
  - the investors C4 component diagram, both [Mermaid](../../docs/diagrams/mermaid/c4-3-components-investors.md) and [draw.io](../../docs/diagrams/drawio/c4-3-components-investors.drawio);
  - the C4 context diagram's relation from the investor to the service, in Mermaid and draw.io, which lists the operations by name and gains "lists investors";
  - [`docs/traceability.md`](../../docs/traceability.md), with an FR-013 row, the new repository test in the NFR-001 and NFR-003 rows, and a "Spec 002 success criteria" sub-table (`002/SC-001` … `002/SC-005`).
- **Rationale**:
  - The OpenAPI file is the single design contract of the API, and the runtime document must match it. A second copy under spec 002 would drift from it.
  - The constitution requires the C4 diagrams and the README to reflect a feature before it is done.
  - The container diagram stays as it is: no context, container or call between contexts changes. The context diagram changes only because its relation text lists every operation.
- **Alternatives considered**: a separate `specs/002-investor-listing/contracts/openapi.yaml` with only the new path. Rejected, to keep one contract.
