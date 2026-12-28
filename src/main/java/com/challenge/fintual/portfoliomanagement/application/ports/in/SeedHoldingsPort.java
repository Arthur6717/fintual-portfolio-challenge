package com.challenge.fintual.portfoliomanagement.application.ports.in;

import com.challenge.fintual.portfoliomanagement.domain.exceptions.InsufficientUnitsException;
import com.challenge.fintual.portfoliomanagement.domain.exceptions.InvalidOrderException;
import com.challenge.fintual.portfoliomanagement.domain.exceptions.PortfolioNotFoundException;
import com.challenge.fintual.portfoliomanagement.domain.exceptions.UnknownStockException;

/**
 * Seeding only (NFR-008): assigns holdings to a portfolio directly, without buy orders. Their units are reserved
 * in Market Data all or nothing, so they still come out of the units available (FR-010), but no price is
 * fetched and the {@code GOVT} balance does not change. Used by the startup seeder in {@code entrypoints/jobs},
 * never by the API (architecture.md, "Dependencies").
 */
public interface SeedHoldingsPort {

    /**
     * @throws PortfolioNotFoundException  if the portfolio does not exist
     * @throws UnknownStockException       if a ticker is not in the catalog (e.g. {@code GOVT})
     * @throws InvalidOrderException       if a quantity is 0 or less
     * @throws InsufficientUnitsException  if the units of a holding cannot all be reserved; units reserved for
     *                                     earlier holdings of the command are given back and nothing is assigned
     */
    void seedHoldings(SeedHoldingsCommand command);
}
