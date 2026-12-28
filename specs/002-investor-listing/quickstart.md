# Quickstart: Investor Listing

**Feature**: [spec.md](./spec.md) | **Plan**: [plan.md](./plan.md) | **Contract**: [openapi.yaml](../001-portfolio-service-baseline/contracts/openapi.yaml) (`listInvestors`)

How to check FR-013 end to end. The field list and the order rule are in [data-model.md](./data-model.md); they are not repeated here.

## Prerequisites

- Java 25 and the Maven wrapper (or Docker), as in the [README](../../README.md#running-it).
- `curl` and `jq` for the manual checks.

## Automated checks

```bash
./mvnw test -Dtest='InMemoryInvestorRepositoryTest,ListInvestorsUseCaseTest,InvestorGetControllerTest'
./mvnw verify          # all tests, including features/investors/list_investors.feature, and the 80% JaCoCo gate
```

Expected: every test passes and `verify` reports line coverage of at least 80%.

## Manual checks

Start the service with the default configuration (`./mvnw spring-boot:run`), then:

```bash
BASE=http://localhost:8080/api/v1
```

| # | Step | Expected | Spec |
|---|---|---|---|
| 1 | `curl -s $BASE/investors \| jq '.investors \| length'` right after startup | `10` (the seeded investors) | US1 scenario 1, SC-001 |
| 2 | `curl -s $BASE/investors \| jq 'keys, (.investors[0] \| keys)'` | `["investors"]`, then `["accountId","investorId","name","portfolioId"]`, nothing else | scenarios 1 and 8 |
| 3 | `PF=$(curl -s $BASE/investors \| jq -r '.investors[0].portfolioId'); curl -s $BASE/portfolios/$PF` | 200. Its `accountId` is the one the listing gave for that investor | scenario 2, SC-001 |
| 4 | Create "Zoe", "Álvaro", "Alberto" and "ana" with `POST $BASE/investors`, then `curl -s $BASE/investors \| jq -r '.investors[].name'` | 14 names. "Alberto" comes before "Álvaro", "ana" sits among the A names (not after "Zoe"), and "Zoe" is listed after every name that starts with A to Y | scenarios 3, 9 and 10 |
| 5 | Request the listing twice and `diff` the two bodies | No difference. The 100 repetitions of SC-003 are automated in `list_investors.feature` (T005(e)) | scenario 7, SC-003 |
| 6 | `curl -s "$BASE/investors?page=2&name=Ana" \| jq '.investors \| length'` | Same length as without parameters: they are ignored | Edge Cases |
| 7 | `curl -s -o /dev/null -w '%{time_total}\n' $BASE/investors` | Well under 1 second | SC-005 |

The empty list (scenario 6, SC-004) needs `seeding.investors: 0`. It is covered by `ListInvestorsUseCaseTest` and `InvestorGetControllerTest`. To try it by hand, start with `./mvnw spring-boot:run -Dspring-boot.run.arguments=--seeding.investors=0` and check that `curl -s $BASE/investors` prints `{"investors":[]}` with status 200.

## Documentation checks

- Swagger UI (`/swagger-ui.html`) shows `GET /api/v1/investors` under **Investors**, with the `InvestorListResponse` body (an `investors` array of `InvestorSummaryResponse`).
- The README endpoint table and the investors C4 component diagram (Mermaid and draw.io) show the listing.
- `docs/traceability.md` has an FR-013 row.
