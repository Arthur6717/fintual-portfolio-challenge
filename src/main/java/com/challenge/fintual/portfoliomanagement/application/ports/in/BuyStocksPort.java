package com.challenge.fintual.portfoliomanagement.application.ports.in;

import com.challenge.fintual.portfoliomanagement.domain.exceptions.InsufficientFundsException;
import com.challenge.fintual.portfoliomanagement.domain.exceptions.InvalidOrderException;
import com.challenge.fintual.portfoliomanagement.domain.exceptions.PortfolioNotFoundException;
import com.challenge.fintual.portfoliomanagement.domain.exceptions.UnknownStockException;

/**
 * Buys whole shares of a stock with the account's {@code GOVT} balance, FILL_OR_KILL or IMMEDIATE_OR_CANCEL
 * (FR-004, FR-005, FR-010). Thread-safe: concurrent buys never overspend an account nor take more units than
 * the market has (NFR-003).
 */
public interface BuyStocksPort {

    /**
     * @return the processed order: filled, partially filled or cancelled (none of them is an error)
     * @throws PortfolioNotFoundException  if the portfolio does not exist
     * @throws UnknownStockException       if the ticker is {@code GOVT} or not in the catalog
     * @throws InsufficientFundsException  if the balance does not cover the fillable quantity; nothing changes
     * @throws InvalidOrderException       if the quantity is not positive
     */
    OrderResult buyStocks(BuyStocksCommand command);
}
