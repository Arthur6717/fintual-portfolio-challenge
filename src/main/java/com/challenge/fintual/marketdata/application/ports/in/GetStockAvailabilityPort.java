package com.challenge.fintual.marketdata.application.ports.in;

import com.challenge.fintual.marketdata.domain.exceptions.UnknownStockException;

/**
 * The units available in the market for several stocks (FR-010): the fillable quantity of a buy (FR-004) and
 * the seeding feasibility check (NFR-008).
 */
public interface GetStockAvailabilityPort {

    /**
     * @throws UnknownStockException if any ticker is not in the catalog
     */
    StockAvailabilities getStockAvailability(GetStockAvailabilityQuery query);
}
