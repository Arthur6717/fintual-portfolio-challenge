# 9. API versioning by path segment

Date: 2026-12-26

## Status

Accepted

## Context

The service is used only through a REST API, with no UI. Clients need a stable contract, and a breaking change should be possible later without breaking existing clients. The project's API rules ask for the version in the path.

## Decision

- Use Spring's built-in API versioning, resolved from the path: `spring.mvc.apiversion.use.path-segment: 1` and `spring.mvc.apiversion.supported: 1`.
- Controllers map `/api/{version}/...` with `version = "1"`, so every endpoint is `/api/v1/...`.
- An unsupported version, such as `/api/v2/...`, is rejected with 400 by the framework.
- The contract is documented with springdoc-openapi.

## Alternatives considered

- **Hardcoded `/api/v1/` prefixes:** they look the same, but a v2 would need duplicated controllers and custom routing.
- **Header or media-type versioning:** less visible in URLs, logs and `curl`, and not what the API rules ask for.

## Consequences

- The version is visible in every URL and easy to test.
- A v2 endpoint can be added next to v1 by declaring another supported version.
- It relies on a recent Spring feature, Spring Framework 7 with Spring Boot 4.2.

## References

- [research.md, R1](../../specs/001-portfolio-service-baseline/research.md)
- [OpenAPI contract](../../specs/001-portfolio-service-baseline/contracts/)
