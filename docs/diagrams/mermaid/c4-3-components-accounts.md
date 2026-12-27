# C4 Level 3 - Components: accounts

Accounts owns the investor's money: one account per investor with a single balance held in the `GOVT` debt fund (FR-002, FR-004), and the deposits into it (FR-012). It never calls another context.

```mermaid
C4Component
title C4 Level 3 - Components: accounts

Component_Ext(ctrl, "DepositPostController", "entrypoints/api", "POST /api/v1/accounts/{id}/deposits (201). Rejects 0, negative or more than 2 decimals with 400.")
Component_Ext(invAcl, "investors: AccountsAccountOpener", "investors.infrastructure.acl", "Opens the account of a new investor.")
Component_Ext(pmAcl, "portfoliomanagement: AccountsAccountBalances", "portfoliomanagement.infrastructure.acl", "Reads, decreases (buy) and increases (sell) the GOVT balance.")
Container_Boundary(acc, "accounts (bounded context)") {
    Component(deposit, "DepositUseCase", "@UseCase, implements DepositPort", "Checks the amount, increases the balance atomically and keeps the deposit record (FR-012). Takes no order lock.")
    Component(open, "OpenAccountUseCase", "@UseCase, implements OpenAccountPort", "Opens exactly one account per investor with its initial balance (FR-002).")
    Component(balance, "Balance use cases", "@UseCase, Get/Decrease/IncreaseBalancePort", "GetBalanceUseCase, DecreaseBalanceUseCase, IncreaseBalanceUseCase: read and change the single GOVT balance (FR-004).")
    Component(domain, "Domain model", "accounts.domain", "Account (single GOVT balance, never negative), Deposit, AmountRules and the domain exceptions. Pure Java, truncating amounts (FR-005).")
    ComponentDb(deposits, "InMemoryDepositRepository", "implements DepositRepository", "Deposit records (id, account id, amount, timestamp).")
    ComponentDb(accounts, "InMemoryAccountRepository", "implements AccountRepository", "Accounts by id. update() runs each change inside ConcurrentHashMap.compute: the short internal lock.")
}

Rel(ctrl, deposit, "deposit(DepositCommand)", "DepositPort")
Rel(invAcl, open, "openAccount", "OpenAccountPort")
Rel(pmAcl, balance, "getBalance / decreaseBalance / increaseBalance", "ports/in")
Rel(deposit, domain, "Deposit.receive")
Rel(deposit, accounts, "update(id, increase)", "AccountRepository")
Rel(deposit, deposits, "save", "DepositRepository")
Rel(open, accounts, "add", "AccountRepository")
Rel(balance, accounts, "find / update(id, change)", "AccountRepository")

UpdateLayoutConfig($c4ShapeInRow="3", $c4BoundaryInRow="1")
```

- Thread safety: every balance change is one atomic `ConcurrentHashMap.compute` per account. Orders reach it while holding Portfolio Management's account lock (account lock first, then this `compute`); deposits reach it without that lock, since they only add money (architecture.md, "Thread safety").
- A deposit is rejected, never truncated, when it has more than 2 decimals; trailing zeros do not count (FR-012).

An editable draw.io version of this diagram is in [`c4-3-components-accounts.drawio`](../drawio/c4-3-components-accounts.drawio).
