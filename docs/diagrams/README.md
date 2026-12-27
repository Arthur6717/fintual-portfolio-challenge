# Architecture diagrams

C4 model diagrams of the Portfolio Management Service, in Mermaid (NFR-005), in `mermaid/`. Each one has an editable draw.io version, the `.drawio` file of the same name in `drawio/`, with the same content.

| View | Mermaid | draw.io |
|---|---|---|
| Level 1: system context | [c4-1-context.md](./mermaid/c4-1-context.md) | [c4-1-context.drawio](./drawio/c4-1-context.drawio) |
| Level 2: containers | [c4-2-container.md](./mermaid/c4-2-container.md) | [c4-2-container.drawio](./drawio/c4-2-container.drawio) |
| Level 3: `investors` components | [c4-3-components-investors.md](./mermaid/c4-3-components-investors.md) | [c4-3-components-investors.drawio](./drawio/c4-3-components-investors.drawio) |
| Level 3: `accounts` components | [c4-3-components-accounts.md](./mermaid/c4-3-components-accounts.md) | [c4-3-components-accounts.drawio](./drawio/c4-3-components-accounts.drawio) |
| Level 3: `portfoliomanagement` components | [c4-3-components-portfoliomanagement.md](./mermaid/c4-3-components-portfoliomanagement.md) | [c4-3-components-portfoliomanagement.drawio](./drawio/c4-3-components-portfoliomanagement.drawio) |
| Level 3: `marketdata` components | [c4-3-components-marketdata.md](./mermaid/c4-3-components-marketdata.md) | [c4-3-components-marketdata.drawio](./drawio/c4-3-components-marketdata.drawio) |
| Dynamic: buy order (lock order, price before the lock) | [dynamic-buy-order.md](./mermaid/dynamic-buy-order.md) | [dynamic-buy-order.drawio](./drawio/dynamic-buy-order.drawio) |
| Dynamic: rebalance (parallel price calls, read-only) | [dynamic-rebalance.md](./mermaid/dynamic-rebalance.md) | [dynamic-rebalance.drawio](./drawio/dynamic-rebalance.drawio) |

GitHub renders the Mermaid blocks directly. Open the `.drawio` files with [diagrams.net](https://app.diagrams.net) or the draw.io IDE plugin. Update a diagram when a feature changes a context, a container or a call between contexts (constitution, "Technical and Documentation Constraints").
