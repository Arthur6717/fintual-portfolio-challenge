package com.challenge.fintual.marketdata.domain.exceptions;

import com.challenge.fintual.shared.domain.exceptions.DomainException;

import java.util.Collection;
import java.util.Collections;
import java.util.SortedSet;
import java.util.TreeSet;

/**
 * One or more requested tickers are not in the stock catalog (FR-008). {@code GOVT} is always unknown, since
 * the debt fund is never a stock. Mapped to 422 (research R9).
 */
public class UnknownStockException extends DomainException {

    private final SortedSet<String> tickers;

    public UnknownStockException(Collection<String> tickers) {
        this(new TreeSet<>(tickers));
    }

    private UnknownStockException(SortedSet<String> tickers) {
        super("Unknown stock(s): " + tickers);
        this.tickers = Collections.unmodifiableSortedSet(tickers);
    }

    /** The unknown tickers, sorted. */
    public SortedSet<String> tickers() {
        return tickers;
    }
}
