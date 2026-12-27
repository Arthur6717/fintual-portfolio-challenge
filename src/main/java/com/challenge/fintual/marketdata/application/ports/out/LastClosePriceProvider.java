package com.challenge.fintual.marketdata.application.ports.out;

import java.math.BigDecimal;
import java.util.Map;
import java.util.Set;

/**
 * Last closing prices of several stocks in one call (FR-009), read through the price history cache
 * (NFR-010). Lookups run in parallel inside the implementation (NFR-003).
 */
public interface LastClosePriceProvider {

    /**
     * @param tickers catalog tickers
     * @return the most recent close of each ticker; tickers without history are absent (FR-009)
     */
    Map<String, BigDecimal> lastCloses(Set<String> tickers);
}
