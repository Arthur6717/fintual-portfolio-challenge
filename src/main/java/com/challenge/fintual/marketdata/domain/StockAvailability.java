package com.challenge.fintual.marketdata.domain;

import java.util.Objects;
import java.util.UUID;

/**
 * The units of one stock available in the market, shared by every investor (FR-010).
 *
 * <p>Invariant: {@code 0 ≤ availableUnits ≤ maxUnits}. Executed buys and the startup seeding reserve units;
 * executed sells release them. The two reservation modes are the market side of the buy order types
 * (FR-004), without Market Data knowing about orders:
 * <ul>
 *   <li>{@link #reserveAllOrNothing(long)}: everything or nothing (what FILL_OR_KILL needs);</li>
 *   <li>{@link #reserveUpTo(long)}: as much as is available (what IMMEDIATE_OR_CANCEL needs).</li>
 * </ul>
 *
 * <p>Not thread-safe by design (the domain has no locks): it is changed only inside the repository's atomic
 * per-ticker update (research R7).
 */
public final class StockAvailability {

    private final UUID id;
    private final String ticker;
    private final long maxUnits;
    private long availableUnits;

    private StockAvailability(UUID id, String ticker, long maxUnits, long availableUnits) {
        this.id = id;
        this.ticker = ticker;
        this.maxUnits = maxUnits;
        this.availableUnits = availableUnits;
    }

    /**
     * A stock with all its units available.
     *
     * @param maxUnits the configured {@code max-units-per-stock} (NFR-009)
     * @throws IllegalArgumentException if {@code maxUnits} is not positive
     */
    public static StockAvailability full(String ticker, long maxUnits) {
        Objects.requireNonNull(ticker, "ticker");
        if (maxUnits <= 0) {
            throw new IllegalArgumentException("maxUnits must be positive: " + maxUnits);
        }
        return new StockAvailability(UUID.randomUUID(), ticker, maxUnits, maxUnits);
    }

    /**
     * Reserves {@code quantity} units if all of them are available, otherwise none.
     *
     * @return {@code quantity}, or 0 when fewer units are available
     */
    public long reserveAllOrNothing(long quantity) {
        requirePositive(quantity);
        if (availableUnits < quantity) {
            return 0;
        }
        availableUnits -= quantity;
        return quantity;
    }

    /**
     * Reserves as many of {@code quantity} units as are available.
     *
     * @return {@code min(quantity, available)}; 0 when nothing is available
     */
    public long reserveUpTo(long quantity) {
        requirePositive(quantity);
        long reserved = Math.min(quantity, availableUnits);
        availableUnits -= reserved;
        return reserved;
    }

    /**
     * Puts previously reserved units back in the market (a sell, FR-010).
     *
     * @throws IllegalStateException if the result would exceed {@code maxUnits}; it cannot happen when only
     *                               reserved units are returned
     */
    public void release(long quantity) {
        requirePositive(quantity);
        if (quantity > maxUnits - availableUnits) {
            throw new IllegalStateException("Releasing " + quantity + " units of " + ticker + " would exceed its "
                    + maxUnits + " units (" + availableUnits + " available)");
        }
        availableUnits += quantity;
    }

    /** A copy with the same id and units, for the repository's copy-on-load/save (research R7). */
    public StockAvailability copy() {
        return new StockAvailability(id, ticker, maxUnits, availableUnits);
    }

    public UUID id() {
        return id;
    }

    public String ticker() {
        return ticker;
    }

    public long maxUnits() {
        return maxUnits;
    }

    public long availableUnits() {
        return availableUnits;
    }

    private static void requirePositive(long quantity) {
        if (quantity <= 0) {
            throw new IllegalArgumentException("Quantity must be positive: " + quantity);
        }
    }
}
