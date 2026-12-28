package com.challenge.fintual.portfoliomanagement.domain.exceptions;

import com.challenge.fintual.shared.domain.exceptions.DomainException;

import java.util.Collection;
import java.util.Collections;
import java.util.SortedSet;
import java.util.TreeSet;

/**
 * One or more tickers of an order (or, later, an allocation) are not in Market Data's stock catalog (FR-004,
 * FR-008). {@code GOVT} is always unknown: the debt fund is the account's balance, never a stock. Mapped to 422
 * (research R9).
 *
 * <p>Portfolio Management's own exception: it never imports Market Data's domain (architecture.md, "Between
 * contexts"). Use cases check tickers through {@code StockCatalog} before any other Market Data call, so
 * Market Data's own unknown-stock rejection never reaches this context's callers.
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
