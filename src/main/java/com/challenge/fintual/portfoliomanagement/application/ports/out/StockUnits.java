package com.challenge.fintual.portfoliomanagement.application.ports.out;

/**
 * The units of each stock available in the market, shared by every investor and owned by Market Data
 * (FR-010). Each reservation or return is atomic inside Market Data (its short internal lock, taken after the
 * account lock; research R7).
 */
public interface StockUnits {

    /** How a reservation handles a shortage, the market side of the buy order types (FR-004). */
    enum ReservationMode {
        /** Every requested unit, or none (FILL_OR_KILL, seeding). */
        ALL_OR_NOTHING,
        /** As many as are available, possibly none (IMMEDIATE_OR_CANCEL). */
        UP_TO
    }

    /** The units of {@code ticker} available now. */
    long available(String ticker);

    /**
     * Takes units out of the market atomically.
     *
     * @return the units actually reserved; 0 when none
     */
    long reserve(String ticker, long quantity, ReservationMode mode);

    /** Gives units back to the market after a sell; it cannot fail for units reserved before. */
    void returnUnits(String ticker, long quantity);
}
