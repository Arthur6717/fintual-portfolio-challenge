package com.challenge.fintual.marketdata.application.ports.in;

import com.challenge.fintual.marketdata.domain.exceptions.PriceUnavailableException;
import com.challenge.fintual.marketdata.domain.exceptions.UnknownStockException;

/**
 * Current Price (FR-006): the current price of several stocks in a single call. Used by buy and sell orders
 * (FR-004) and by the rebalance (FR-007). Lookups run in parallel inside Market Data; callers see a
 * synchronous result (NFR-003).
 */
public interface GetCurrentPricesPort {

    /**
     * @throws UnknownStockException     if any ticker is not in the catalog ({@code GOVT} included)
     * @throws PriceUnavailableException if any ticker has no price history
     */
    CurrentPrices getCurrentPrices(GetCurrentPricesQuery query);
}
