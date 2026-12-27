package com.challenge.fintual.portfoliomanagement.domain;

import java.util.List;
import java.util.Objects;
import java.util.SortedMap;
import java.util.TreeMap;
import java.util.UUID;

/**
 * The portfolio of an investor's account: the stocks it holds (FR-003). Exactly one per account, created
 * together with the investor (FR-001); the money not invested in stocks is the account's {@code GOVT} balance,
 * owned by Accounts, never a holding.
 *
 * <p>Holdings are kept by ticker, sorted, with no entry at quantity 0. Orders (US3) add and remove shares, and
 * the target allocation (US4) is added to this entity by the later stories. The rebalance is deliberately not
 * a method of this entity but a domain service (domain.md, "Why the rebalance is a domain service").
 *
 * <p>Not thread-safe by design (the domain has no locks): it is changed only under the investor's account lock
 * and stored as a copy (research R7).
 */
public final class Portfolio {

    private final UUID id;
    private final UUID accountId;
    private final SortedMap<String, Holding> holdings;

    private Portfolio(UUID id, UUID accountId, SortedMap<String, Holding> holdings) {
        this.id = id;
        this.accountId = accountId;
        this.holdings = holdings;
    }

    /** A new, empty portfolio for an account (FR-001, FR-003). */
    public static Portfolio create(UUID accountId) {
        return new Portfolio(UUID.randomUUID(), Objects.requireNonNull(accountId, "accountId"), new TreeMap<>());
    }

    /** A deep copy with the same ids, for the repository's copy-on-load/save (research R7). */
    public Portfolio copy() {
        // Holdings are immutable, so copying the map is a deep copy.
        return new Portfolio(id, accountId, new TreeMap<>(holdings));
    }

    public UUID id() {
        return id;
    }

    public UUID accountId() {
        return accountId;
    }

    /** The holdings, sorted by ticker; never {@code GOVT}, never at quantity 0. */
    public List<Holding> holdings() {
        return List.copyOf(holdings.values());
    }
}
