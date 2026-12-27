package com.challenge.fintual.marketdata.application.ports.in;

import com.challenge.fintual.marketdata.domain.exceptions.UnknownStockException;

/**
 * Last Close Price (FR-009): the most recent close of several stocks in a single call, read through the price
 * history cache (NFR-010). Used by the rebalance for the price-drop levels (FR-007).
 */
public interface GetLastClosePricesPort {

    /**
     * @return the last closes; a ticker without history is absent
     * @throws UnknownStockException if any ticker is not in the catalog ({@code GOVT} included)
     */
    LastClosePrices getLastClosePrices(GetLastClosePricesQuery query);
}
