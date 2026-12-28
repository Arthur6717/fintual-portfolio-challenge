package com.challenge.fintual.portfoliomanagement.domain;

import com.challenge.fintual.portfoliomanagement.domain.exceptions.AllocationNotDefinedException;
import com.challenge.fintual.portfoliomanagement.domain.exceptions.InsufficientHoldingsException;
import com.challenge.fintual.portfoliomanagement.domain.exceptions.InvalidOrderException;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.SortedMap;
import java.util.TreeMap;
import java.util.UUID;

/**
 * The portfolio of an investor's account: the stocks it holds (FR-003). Exactly one per account, created
 * together with the investor (FR-001); the money not invested in stocks is the account's {@code GOVT} balance,
 * owned by Accounts, never a holding.
 *
 * <p>Holdings are kept by ticker, sorted, with no entry at quantity 0. Buys add shares ({@link #addStocks}) and
 * sells remove them ({@link #removeStocks}), never more than held (FR-003). The target allocation is set or
 * replaced as a whole ({@link #replaceAllocation}; FR-011) and never changes the holdings. The rebalance is deliberately not
 * a method of this entity but a domain service (domain.md, "Why the rebalance is a domain service").
 *
 * <p>Not thread-safe by design (the domain has no locks): it is changed only under the investor's account lock
 * and stored as a copy (research R7).
 */
public final class Portfolio {

    private final UUID id;
    private final UUID accountId;
    private final SortedMap<String, Holding> holdings;
    private TargetAllocation targetAllocation;

    private Portfolio(UUID id, UUID accountId, SortedMap<String, Holding> holdings,
                      TargetAllocation targetAllocation) {
        this.id = id;
        this.accountId = accountId;
        this.holdings = holdings;
        this.targetAllocation = targetAllocation;
    }

    /** A new, empty portfolio for an account (FR-001, FR-003). */
    public static Portfolio create(UUID accountId) {
        return new Portfolio(UUID.randomUUID(), Objects.requireNonNull(accountId, "accountId"), new TreeMap<>(),
                null);
    }

    /** A deep copy with the same ids, for the repository's copy-on-load/save (research R7). */
    public Portfolio copy() {
        // Holdings and the allocation are immutable, so copying the map is a deep copy.
        return new Portfolio(id, accountId, new TreeMap<>(holdings), targetAllocation);
    }

    /**
     * Adds bought shares: creates the holding, or increases it keeping its id (FR-003, FR-004).
     *
     * @throws InvalidOrderException if the quantity is not positive
     */
    public void addStocks(String ticker, long quantity) {
        Order.requirePositiveQuantity(quantity);
        Holding current = holdings.get(ticker);
        holdings.put(ticker, current == null
                ? Holding.of(ticker, quantity)
                : current.withQuantity(Math.addExact(current.quantity(), quantity)));
    }

    /**
     * Removes sold shares, and the whole holding when it reaches 0 (FR-003). Nothing changes when rejected.
     *
     * @throws InvalidOrderException         if the quantity is not positive
     * @throws InsufficientHoldingsException if the ticker is not held, or fewer shares are held
     */
    public void removeStocks(String ticker, long quantity) {
        Order.requirePositiveQuantity(quantity);
        requireHeld(ticker, quantity);
        long left = holdings.get(ticker).quantity() - quantity;
        if (left == 0) {
            holdings.remove(ticker);
        } else {
            holdings.put(ticker, holdings.get(ticker).withQuantity(left));
        }
    }

    /**
     * Checks that at least {@code quantity} shares of {@code ticker} are held: a sale never exceeds the holding
     * (FR-003).
     *
     * @throws InsufficientHoldingsException if they are not
     */
    public void requireHeld(String ticker, long quantity) {
        long held = quantityOf(ticker);
        if (held < quantity) {
            throw new InsufficientHoldingsException(ticker, quantity, held);
        }
    }

    /** Whole shares of {@code ticker} held; 0 when it is not held. */
    public long quantityOf(String ticker) {
        Holding holding = holdings.get(ticker);
        return holding == null ? 0 : holding.quantity();
    }

    /** Sets the target allocation, replacing any previous one as a whole; holdings do not change (FR-011). */
    public void replaceAllocation(TargetAllocation allocation) {
        this.targetAllocation = Objects.requireNonNull(allocation, "allocation");
    }

    /**
     * The target allocation, required by the rebalance (FR-011).
     *
     * @throws AllocationNotDefinedException if none was set
     */
    public TargetAllocation requireAllocation() {
        if (targetAllocation == null) {
            throw new AllocationNotDefinedException(id);
        }
        return targetAllocation;
    }

    /** The target allocation, or empty when none was set yet. */
    public Optional<TargetAllocation> targetAllocation() {
        return Optional.ofNullable(targetAllocation);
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
