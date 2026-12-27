package com.challenge.fintual.marketdata.application.ports.out;

import com.challenge.fintual.marketdata.domain.exceptions.PriceUnavailableException;

import java.math.BigDecimal;
import java.util.Map;
import java.util.Set;

/**
 * Current prices of several stocks in one call (FR-006). Today a simulation of an external price API with
 * latency (NFR-003); a real API can replace it without touching the use cases.
 *
 * <p>Implementations look tickers up in parallel and return synchronously, so callers never see the
 * parallelism (NFR-003). Current prices are never cached (NFR-010).
 */
public interface CurrentPriceProvider {

    /**
     * @param tickers catalog tickers
     * @return one price per ticker, with 2 decimals
     * @throws PriceUnavailableException if any ticker has no price history (FR-006)
     */
    Map<String, BigDecimal> currentPrices(Set<String> tickers);
}
