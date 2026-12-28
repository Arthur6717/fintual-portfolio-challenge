package com.challenge.fintual.portfoliomanagement.application.ports.in;

import com.challenge.fintual.portfoliomanagement.domain.exceptions.InvalidAllocationException;
import com.challenge.fintual.portfoliomanagement.domain.exceptions.PortfolioNotFoundException;
import com.challenge.fintual.portfoliomanagement.domain.exceptions.UnknownStockException;

/**
 * Sets or replaces, as a whole, the target allocation of a portfolio (FR-011). Holdings and the {@code GOVT}
 * balance never change. A rejected allocation leaves the previous one in force.
 */
public interface SetAllocationPort {

    /**
     * @return the allocation now in force
     * @throws PortfolioNotFoundException  if the portfolio does not exist
     * @throws InvalidAllocationException  if the weights break a rule (empty, ≤ 0, more than two decimals, not
     *                                     adding up to 100.00, {@code GOVT}, a ticker twice)
     * @throws UnknownStockException       if a ticker is not in the catalog
     */
    AllocationView setAllocation(SetAllocationCommand command);
}
