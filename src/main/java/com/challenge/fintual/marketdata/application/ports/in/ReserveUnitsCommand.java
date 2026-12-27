package com.challenge.fintual.marketdata.application.ports.in;

import java.util.Objects;

/**
 * @param ticker   a catalog stock
 * @param quantity the units wanted, positive
 * @param mode     how a shortage is handled
 */
public record ReserveUnitsCommand(String ticker, long quantity, Mode mode) {

    /**
     * @throws IllegalArgumentException if the quantity is not positive
     */
    public ReserveUnitsCommand {
        Objects.requireNonNull(ticker, "ticker");
        Objects.requireNonNull(mode, "mode");
        if (quantity <= 0) {
            throw new IllegalArgumentException("Quantity must be positive: " + quantity);
        }
    }

    /**
     * How a reservation handles a shortage of units. These are the market side of the buy order types of
     * FR-004, so Market Data never sees order types:
     * <ul>
     *   <li>{@link #ALL_OR_NOTHING} = FILL_OR_KILL (and the startup seeding);</li>
     *   <li>{@link #UP_TO} = IMMEDIATE_OR_CANCEL.</li>
     * </ul>
     */
    public enum Mode {
        /** Every requested unit, or none when fewer are available. */
        ALL_OR_NOTHING,
        /** As many of the requested units as are available, possibly none. */
        UP_TO
    }
}
