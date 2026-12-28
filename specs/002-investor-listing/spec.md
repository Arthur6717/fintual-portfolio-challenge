# Feature Specification: Investor Listing

**Feature Branch**: `team-abc-task002-investors-listing`

**Created**: 2026-12-27

**Status**: Draft

**Input**: User description: "Investor listing endpoint (FR-013): GET /api/v1/investors returns every investor (API-created and seeded) with investorId, name, accountId and portfolioId, ordered by name then id, empty list when there are none, no pagination. Lives in the investors bounded context."

## How to read this spec

- **Source of truth**: `INITIAL_REQUIREMENTS.md` (project root). FR-013 defines this feature, and the rules it relies on (FR-001, FR-003, NFR-008, NFR-011) are defined there too. This spec does **not** repeat them. When this spec and that file disagree, that file wins.
- This spec adds only what the source does not give: the user journey, how it is tested on its own, concrete acceptance examples, measurable success criteria, and the assumptions and open questions found while reading the source.
- Names and ids in the scenarios are illustrative.
- How the service is built (context, ports, API shape, test layers) is governed by `.claude/CLAUDE.md`, `.claude/rules/` and `.specify/memory/constitution.md`, and is decided in the plan, not here. The resource shape stated in the input (`GET /api/v1/investors`) is already listed in `.claude/rules/api.md`.

## Clarifications

### Session 2026-12-27

- Q: When two names differ only in letter case or accents, which comes first? → A: Neither: names are compared ignoring letter case and accents, with a language-neutral collation (FR-013), so "Álvaro" sorts next to "Alberto" and "ana" next to "Ana". Names that compare equal are ordered by id (FR-013-A).
- Q: When names compare equal, should the ids be compared as the text the API returns or in Java's built-in UUID order? → A: As the text the API returns (the canonical lowercase form), so a client can check the order by comparing the returned values (FR-013-B, FR-013).

## User Scenarios & Testing *(mandatory)*

### User Story 1 - List every investor to find their ids (Priority: P1)

A client of the service (a developer, a tester or a future front end) needs the ids of the existing investors, accounts and portfolios before calling any other operation: view a portfolio, place an order, set an allocation, ask for a rebalance or make a deposit. Today those ids are only returned once, when an investor is created, and the investors created by the startup seeding never return them to anyone. The listing gives every investor with its three ids in one stable order.

**Requirements covered**: FR-013 (with FR-001, FR-003, NFR-008 and NFR-011 as referenced there).

**Why this priority**: it is the only story of this feature. Without it, the seeded investors cannot be used through the service at all, because their ids are unknown.

**Independent Test**: start the service with the default seeding, ask for the listing and use one of the returned portfolio ids to view that portfolio. Then create an investor and check that it appears in the listing, in its place in the order. No other operation needs to change.

**Acceptance Scenarios**:

1. **Given** the service started with the default seeding (10 investors) and no investor has been created since, **When** the listing is requested, **Then** it returns exactly 10 items, each with an investor id, a name, an account id and a portfolio id, and nothing else.
2. **Given** the listing from scenario 1, **When** any returned portfolio id is used to view that portfolio (FR-003), **Then** the portfolio is found, and the account id shown there is the one the listing returned for that investor.
3. **Given** the seeded investors, **When** an investor named "Ana" is created through the service (FR-001) and the listing is requested, **Then** the listing contains 11 items, and "Ana" appears with exactly the three ids its creation returned.
4. **Given** investors named "Carla", "Ana" and "Bruno", **When** the listing is requested, **Then** they appear in the order "Ana", "Bruno", "Carla".
5. **Given** two investors that are both named "Ana", **When** the listing is requested, **Then** both appear, next to each other, ordered by their investor id compared as returned text: the one whose id is `0f3a…` comes before the one whose id is `e47c…`.
6. **Given** a service with no investors (seeding set to 0 investors and none created), **When** the listing is requested, **Then** it succeeds with an empty list, not a "not found" error.
7. **Given** any set of investors, **When** the listing is requested twice with no investor created in between, **Then** both responses are identical (same items, same order), and the listing changes nothing in the service.
8. **Given** an investor whose account holds a balance and whose portfolio holds stocks, **When** the listing is requested, **Then** its item shows no balance, holding or price.
9. **Given** investors named "Zoe", "Álvaro", "Alberto" and "Beatriz", **When** the listing is requested, **Then** they appear in the order "Alberto", "Álvaro", "Beatriz", "Zoe": accents do not push a name after "Z".
10. **Given** investors named "ana", "Bruno" and "Ana", **When** the listing is requested, **Then** "ana" and "Ana" appear first, next to each other and ordered by their investor id, and "Bruno" comes after them: letter case does not decide the order.

---

### Edge Cases

- **Duplicate names**: names are not unique (FR-001), so two investors with the same name are both listed and ordered between themselves by id (scenario 5).
- **Name comparison**: names that differ only in letter case or accents (e.g. "ana" and "Ana", "Alvaro" and "Álvaro") compare as equal, so they are ordered between themselves by id, like duplicate names (FR-013, scenarios 9 and 10).
- **No investors**: empty list, success (scenario 6).
- **Creation while listing**: an investor being created at the same moment as the listing either appears with all three ids or does not appear yet. An item never has a missing account id or portfolio id.
- **Seeded and created investors together**: both kinds appear in the same list, in the same order, with nothing that tells them apart (FR-013 lists both alike).
- **Names with surrounding spaces**: a name is stored without the spaces around it at creation (FR-001), so the listing shows and orders the stored name.
- **Request with query parameters** (e.g. a page number or a name filter): pagination and filters are out of scope (FR-013), so they have no effect on the result.

## Requirements *(mandatory)*

The item below binds the requirement of the same ID in `INITIAL_REQUIREMENTS.md`, in full, by reference. The short label only identifies it; the definition stays in the source.

### Functional Requirements

| ID | Label | Story | Notes for this spec |
|---|---|---|---|
| **FR-013** | Investor listing | US1 | Every investor, API-created and seeded; id, name, account id and portfolio id only; ordered by name (ignoring letter case and accents, language-neutral), then id compared as returned text; empty list on no investors; no pagination or filters. |

Referenced, not changed by this feature: **FR-001** (how investors and their ids come to exist, names not unique), **FR-003** (the portfolio view, where balance and holdings are read), **NFR-008** (the seeded investors).

### Non-Functional Requirements

| ID | Label | Applies to | Notes for this spec |
|---|---|---|---|
| **NFR-001** | Persistence | US1 | The listing reads the in-memory investors; after a restart it shows the newly seeded ones. |
| **NFR-003** | Thread safety | US1 | A listing taken during concurrent creations has complete items only, each investor at most once (see Edge Cases). It changes no money or units. |
| **NFR-004** | Naming | US1 | Investor, account and portfolio, as in the rest of the service. |
| **NFR-005** | Documentation | US1 | The C4 diagrams show the new read operation of the investors context where they list its operations. |
| **NFR-006** | Testing | US1 | Unit, end-to-end and architecture tests, including the ordering, duplicate-name and empty-list cases. |
| **NFR-007** | Observability | US1 | No INFO line (nothing can be rejected); names never logged. |
| **NFR-011** | Security | US1 | Public, like every endpoint; any caller sees every investor's name and ids (the note added to NFR-011 for FR-013). |

### Open questions

The source did not define the following. Both were answered by the user (see Clarifications) and added to `INITIAL_REQUIREMENTS.md`.

- **FR-013-A** (resolved): how names that differ only in letter case or accents compare. They compare as equal, with a language-neutral collation, and are then ordered by id (FR-013).
- **FR-013-B** (resolved): how ids are compared when names are equal. As the canonical lowercase text the listing returns, not in the platform's built-in id order (FR-013).

### Key Entities

- **Investor listing item**: one investor as the listing shows it: its investor id, its name, the id of its account (FR-002) and the id of that account's portfolio (FR-003). It is a read-only summary; it carries no balance, holding or price.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: Right after a start with the default seeding, a client can obtain the ids of all 10 seeded investors, accounts and portfolios with a single request. 100% of the returned portfolio ids open an existing portfolio, and each portfolio shows the account id the listing returned for that investor.
- **SC-002**: 100% of the investors that exist at the moment of the request appear exactly once, whether seeded or created, and no item has a missing field.
- **SC-003**: For any fixed set of investors, repeated requests return the same items in the same order every time (0 differences across 100 consecutive requests).
- **SC-004**: With no investors, the request succeeds every time and returns an empty list.
- **SC-005**: The listing of the default seeded data is returned in under 1 second, since it involves no price lookup or other simulated external call.

## Assumptions

- **Placement**: as the input states, the listing belongs to the investors context, which already knows each investor's name, account id and portfolio id (they are saved together at creation, FR-001). The plan confirms this; no other context is needed.
- **Fields**: the four fields have the same names and formats as in the creation response (FR-001); the name is shown as stored.
- **Query parameters**: unknown query parameters are ignored, as elsewhere in the service; they are not rejected.
- **Size**: the startup data is small (10 investors by default) and investors are only created one request at a time, so returning the whole list in one response is acceptable (the reason FR-013 gives for having no pagination).
- **No change elsewhere**: investor creation, the portfolio view and every other operation stay as they are.
