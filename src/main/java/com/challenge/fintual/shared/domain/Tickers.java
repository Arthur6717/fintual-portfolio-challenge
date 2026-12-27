package com.challenge.fintual.shared.domain;

/**
 * Ticker names with a special meaning across contexts.
 */
public final class Tickers {

    /**
     * The simulated debt fund that holds an account's whole balance not invested in stocks (FR-004).
     *
     * <p>It is not a {@code Stock}: it is never in the Market Data catalog, never bought or sold through
     * orders, and never part of a target allocation or of the rebalance (FR-007).
     */
    public static final String GOVT = "GOVT";

    private Tickers() {
    }
}
