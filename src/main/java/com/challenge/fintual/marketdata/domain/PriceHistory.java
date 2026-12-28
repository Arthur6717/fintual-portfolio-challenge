package com.challenge.fintual.marketdata.domain;

import java.math.BigDecimal;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * The daily closing price history of one stock: the last three months (FR-008, NFR-002).
 *
 * <p>Immutable: generated once at startup and never changed while the service runs (NFR-002). Closes are kept
 * in ascending date order, so {@link #lastClose()} is O(1). A ticker may have no history at all; it is then
 * an empty history, not a missing one (FR-009; research R6).
 */
public final class PriceHistory {

    private final UUID id;
    private final String ticker;
    private final List<DailyClose> closes;

    /**
     * @param closes in strictly ascending date order (one close per day)
     * @throws IllegalArgumentException if the dates are not strictly ascending
     */
    public PriceHistory(String ticker, List<DailyClose> closes) {
        this.ticker = Objects.requireNonNull(ticker, "ticker");
        this.closes = List.copyOf(closes);
        for (int i = 1; i < this.closes.size(); i++) {
            if (!this.closes.get(i).date().isAfter(this.closes.get(i - 1).date())) {
                throw new IllegalArgumentException("Closes of " + ticker + " are not in strictly ascending date order at "
                        + this.closes.get(i).date());
            }
        }
        this.id = UUID.randomUUID();
    }

    /** The history of a ticker that has no closes. */
    public static PriceHistory empty(String ticker) {
        return new PriceHistory(ticker, List.of());
    }

    /**
     * The most recent close, regardless of the day of the week (FR-009).
     *
     * @return the last entry's close, or empty when the history has no closes
     */
    public Optional<BigDecimal> lastClose() {
        return closes.isEmpty() ? Optional.empty() : Optional.of(closes.getLast().close());
    }

    public boolean isEmpty() {
        return closes.isEmpty();
    }

    public UUID id() {
        return id;
    }

    public String ticker() {
        return ticker;
    }

    /** The closes in ascending date order, unmodifiable. */
    public List<DailyClose> closes() {
        return closes;
    }
}
