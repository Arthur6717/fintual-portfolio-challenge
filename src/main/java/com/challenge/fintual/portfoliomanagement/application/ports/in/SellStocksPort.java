package com.challenge.fintual.portfoliomanagement.application.ports.in;

import com.challenge.fintual.portfoliomanagement.domain.exceptions.InsufficientHoldingsException;
import com.challenge.fintual.portfoliomanagement.domain.exceptions.InvalidOrderException;
import com.challenge.fintual.portfoliomanagement.domain.exceptions.PortfolioNotFoundException;
import com.challenge.fintual.portfoliomanagement.domain.exceptions.UnknownStockException;

/**
 * Sells whole shares of a held stock at its current price, crediting the {@code GOVT} balance and giving the
 * units back to the market (FR-003, FR-004, FR-010). Thread-safe: concurrent sells never sell more than held
 * (NFR-003).
 */
public interface SellStocksPort {

    /**
     * @return the processed order, always filled for the whole quantity
     * @throws PortfolioNotFoundException     if the portfolio does not exist
     * @throws UnknownStockException          if the ticker is {@code GOVT} or not in the catalog
     * @throws InsufficientHoldingsException  if the ticker is not held, or fewer shares are held; nothing changes
     * @throws InvalidOrderException          if the quantity is not positive
     */
    OrderResult sellStocks(SellStocksCommand command);
}
