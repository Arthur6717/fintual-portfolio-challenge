# C4 Level 2 - Containers: Portfolio Management Service

A single deployable: one Spring Boot application, run with Maven or as the Docker image built from the repository's `Dockerfile`. Everything it stores lives in memory; the only file is the generated price history.

```mermaid
C4Container
title C4 Level 2 - Containers: Portfolio Management Service

Person(investor, "Investor", "Uses the REST API through an API client or Swagger UI.")
System_Boundary(srv, "Portfolio Management Service") {
    Container(app, "Portfolio Service", "Java 25, Spring Boot 4.2 Web MVC, Docker", "REST API under /api/v1 with OpenAPI docs and Swagger UI, four bounded contexts in hexagonal layers, startup data seeding (NFR-008), price history LRU cache (NFR-010).")
    ContainerDb(memory, "In-memory stores", "ConcurrentHashMap in the JVM heap", "Investors, accounts, deposits, portfolios and the units available per stock. Entities are stored and returned as copies, lost on restart (NFR-001).")
    ContainerDb(historyFile, "Price history file", "JSON file", "Daily closes of the last three months per NASDAQ-100 ticker, -7% to +7% from day to day, regenerated on every start (NFR-002).")
}
System_Ext(priceApi, "Stock Price API (simulated)", "Simulated in-process: waits 100 to 1000 ms, then applies a random variation to the last close (FR-006, NFR-003).")

Rel(investor, app, "Calls", "JSON/HTTP, /api/v1")
Rel(app, memory, "Loads and saves copies, atomic per-key updates", "Java calls")
Rel(app, historyFile, "Writes it at startup, reads one ticker per cache miss", "Jackson, 100-1000 ms")
Rel(app, priceApi, "Requests current prices in parallel", "virtual threads, 100-1000 ms")

UpdateLayoutConfig($c4ShapeInRow="3", $c4BoundaryInRow="1")
```

- Inside the container the code is packaged by bounded context (`investors`, `accounts`, `portfoliomanagement`, `marketdata`), each with `domain`, `application` and `infrastructure` layers. `entrypoints/api` holds the REST controllers and `entrypoints/jobs` the startup seeder.
- Swagger UI is served by the same container at `/swagger-ui.html`; the OpenAPI document at `/v3/api-docs`.
- The price history file is written to a new temporary file at startup unless `market-data.price-history.file` points elsewhere (the e2e profile reads a fixed file as is).

An editable draw.io version of this diagram is in [`c4-2-container.drawio`](../drawio/c4-2-container.drawio).
