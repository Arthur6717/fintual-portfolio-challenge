# C4 Level 3 - Components: investors

Investors are created (FR-001) and listed (FR-013), never updated or deleted. Creating one is orchestrated here: Investors calls Accounts, then Portfolio Management, each through that context's inbound port from an adapter in `infrastructure/acl/`.

```mermaid
C4Component
title C4 Level 3 - Components: investors

Component_Ext(ctrl, "InvestorPostController", "entrypoints/api", "POST /api/v1/investors (201): name and initial balance, returns the investor, account and portfolio ids.")
Component_Ext(ctrlGet, "InvestorGetController", "entrypoints/api", "GET /api/v1/investors (200): every investor with its name and its investor, account and portfolio ids.")
Component_Ext(seeder, "StartupDataSeeder", "entrypoints/jobs", "Creates the seeded investors at startup (NFR-008).")
Container_Boundary(inv, "investors (bounded context)") {
    Component(uc, "CreateInvestorUseCase", "@UseCase, implements CreateInvestorPort", "Validates the name, opens the account with the initial balance, creates its portfolio, then saves the investor (FR-001).")
    Component(list, "ListInvestorsUseCase", "@UseCase, implements ListInvestorsPort", "Reads every investor and sorts them by name with the FR-013 collation (case and accents ignored), then by id as text (FR-013).")
    Component(domain, "Domain model", "investors.domain", "Investor (name, account id, portfolio id) and InvalidInvestorException. Pure Java.")
    ComponentDb(repo, "InMemoryInvestorRepository", "implements InvestorRepository", "Investors by id, stored as given; findAll returns a copy of every investor, in no order.")
    Component(opener, "AccountsAccountOpener", "acl, implements AccountOpener", "Anti-corruption adapter to Accounts.")
    Component(creator, "PortfolioManagementPortfolioCreator", "acl, implements PortfolioCreator", "Anti-corruption adapter to Portfolio Management.")
}
Component_Ext(accounts, "accounts", "OpenAccountPort", "OpenAccountUseCase: one account per investor, holding the initial balance in GOVT (FR-002).")
Component_Ext(pm, "portfoliomanagement", "CreatePortfolioPort", "CreatePortfolioUseCase: one portfolio per account (FR-003).")

Rel(ctrl, uc, "createInvestor(CreateInvestorCommand)", "CreateInvestorPort")
Rel(seeder, uc, "createInvestor", "CreateInvestorPort")
Rel(uc, domain, "Validates and builds")
Rel(uc, repo, "save", "InvestorRepository")
Rel(ctrlGet, list, "listInvestors(ListInvestorsQuery)", "ListInvestorsPort")
Rel(list, repo, "findAll", "InvestorRepository")
Rel(uc, opener, "1. open(investorId, initialBalance)", "AccountOpener")
Rel(uc, creator, "2. create(accountId)", "PortfolioCreator")
Rel(opener, accounts, "openAccount", "OpenAccountPort")
Rel(creator, pm, "createPortfolio", "CreatePortfolioPort")

UpdateLayoutConfig($c4ShapeInRow="4", $c4BoundaryInRow="1")
```

- Dependency direction: `investors` → `accounts` and `investors` → `portfoliomanagement`; nothing depends on `investors` except the entrypoints (ArchUnit checks that the contexts are free of cycles).
- The initial balance is validated by Accounts (greater than or equal to 0, at most 2 decimals, never truncated; FR-001, FR-012).

An editable draw.io version of this diagram is in [`c4-3-components-investors.drawio`](../drawio/c4-3-components-investors.drawio).
