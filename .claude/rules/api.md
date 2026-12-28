---
paths:
  - "**/entrypoints/api/**"
---

# REST API

## Versioning

- Every endpoint is versioned with Spring's built-in API versioning, resolved from the path: URLs are `/api/v1/...`, and mappings use `/api/{version}/...` and declare `version = "1"`. The `spring.mvc.apiversion` settings live in `application.yaml`.
- A breaking change adds a new version to that endpoint only. Older versions stay until removed on purpose.

## Resources

- Plural nouns, nested under their owner:
  - `POST /api/v1/investors` (201): name and initial balance; returns the investor, account and portfolio ids.
  - `GET /api/v1/investors` (200): every investor (API-created and seeded), each with its id, name, account id and portfolio id, ordered by name then id; wrapped as `{ "investors": [...] }`, with an empty list when there are none. No pagination.
  - `GET /api/v1/portfolios/{id}`: the holdings (ticker and quantity) and the `GOVT` balance.
  - `POST /api/v1/portfolios/{id}/orders` (201): `side`: `BUY` | `SELL`; for buys, `type`: `FILL_OR_KILL` | `IMMEDIATE_OR_CANCEL`.
  - `PUT /api/v1/portfolios/{id}/allocation` (200): replaces the whole allocation.
  - `GET /api/v1/portfolios/{id}/rebalance`.
  - `POST /api/v1/accounts/{id}/deposits` (201): returns the deposit id, the amount and the resulting balance. Idempotency is out of scope: a retried request creates a second deposit.
- `GET` never changes state. The rebalance is only a read-only `GET` (FR-007); no endpoint applies it.
- All endpoints are public, and there is no check that the caller owns the ids it sends (NFR-011). Unknown ids still return 404.

## Controllers and DTOs

- One package per context: `entrypoints/api/<context>/`, with request/response records in `entrypoints/api/<context>/dto/` (`CreateOrderRequest`, `OrderResponse`).
- Controllers are split by HTTP method and named `<Resource><Method>Controller`: `OrderPostController`, `RebalanceGetController`, `PortfolioGetController`, `DepositPostController` (in `entrypoints/api/accounts`) (and `...PutController` / `...DeleteController` if they are ever needed).
- Following the lightweight CQRS split as far as practical (not strictly): `Get` controllers call ports that take a `Query`; `Post`, `Put` and `Delete` controllers call ports that take a `Command`.
- Controllers only call inbound ports (`ports/in`), injected by constructor. They turn the request into the port's `Command`/`Query` record and map the result with the response record's static `from(...)`. No business logic, and no domain entities in requests or responses.
- Input is checked by hand in the controller (required fields, positive whole quantities, known enum values, amounts greater than 0 with at most 2 decimals, never truncated). A failed check throws `InvalidRequestException` (400). Business rules stay in the domain.

## Status codes and errors

- 200 for reads, 201 for creations, orders included.
- A FILL_OR_KILL order cancelled for lack of units, or an IMMEDIATE_OR_CANCEL order partially filled, is not an error: it returns 201 with `status` `FILLED`, `PARTIALLY_FILLED` or `CANCELLED`.
- Errors are `ProblemDetail` (RFC 9457), built in a single `@RestControllerAdvice` in `entrypoints/api/`: 400 for invalid input; 404 only for an unknown id in the path (investor, account, portfolio); 422 for any `DomainException`, including an unknown ticker in the request body and a rebalance without an allocation; and 409 only for duplicates or concurrency conflicts. Never return stack traces.

## Documentation

- springdoc-openapi, with Swagger UI at `/swagger-ui.html`. Every endpoint has an `@Operation` and its error responses (`@ApiResponse` with `ProblemDetail`). DTO fields have a `@Schema` with an example.
