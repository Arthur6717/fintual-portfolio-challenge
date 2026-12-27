package com.challenge.fintual.marketdata.application.ports.in;

import com.challenge.fintual.marketdata.domain.exceptions.UnknownStockException;

/**
 * Puts units of a stock back in the market after an executed sell (FR-010). Atomic per stock (NFR-003); it
 * cannot fail for units that were reserved before.
 */
public interface ReturnUnitsPort {

    /**
     * @throws UnknownStockException if the ticker is not in the catalog
     * @throws IllegalStateException if more units are returned than were reserved
     */
    void returnUnits(ReturnUnitsCommand command);
}
