package com.challenge.fintual.marketdata.application.ports.in;

import com.challenge.fintual.marketdata.domain.exceptions.UnknownStockException;

/**
 * Takes units of a stock out of the market (FR-010): executed buys (FR-004) and the startup seeding (NFR-008).
 * Atomic per stock: concurrent reservations never take more units than are available (NFR-003). Market Data
 * receives only the ticker and quantity, never who reserves them (FR-008).
 */
public interface ReserveUnitsPort {

    /**
     * @return the units actually reserved; 0 when nothing could be reserved
     * @throws UnknownStockException if the ticker is not in the catalog
     */
    ReservedUnits reserveUnits(ReserveUnitsCommand command);
}
