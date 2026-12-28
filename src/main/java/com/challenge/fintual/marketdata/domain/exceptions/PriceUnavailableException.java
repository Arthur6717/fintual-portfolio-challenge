package com.challenge.fintual.marketdata.domain.exceptions;

import com.challenge.fintual.shared.domain.exceptions.DomainException;

import java.util.Collection;
import java.util.Collections;
import java.util.SortedSet;
import java.util.TreeSet;

/**
 * A current price cannot be computed because the ticker has no closing price history (FR-006; research R14).
 *
 * <p>Every catalog ticker gets a generated history at startup (NFR-002), so in the running service this only
 * happens when a fixed history file omits a ticker. Mapped to 422 (research R9).
 */
public class PriceUnavailableException extends DomainException {

    private final SortedSet<String> tickers;

    public PriceUnavailableException(Collection<String> tickers) {
        this(new TreeSet<>(tickers));
    }

    private PriceUnavailableException(SortedSet<String> tickers) {
        super("No current price available, the stock has no price history: " + tickers);
        this.tickers = Collections.unmodifiableSortedSet(tickers);
    }

    /** The tickers without a price, sorted. */
    public SortedSet<String> tickers() {
        return tickers;
    }
}
