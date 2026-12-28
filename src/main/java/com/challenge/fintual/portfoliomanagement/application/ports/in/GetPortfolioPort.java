package com.challenge.fintual.portfoliomanagement.application.ports.in;

import com.challenge.fintual.portfoliomanagement.domain.exceptions.PortfolioNotFoundException;

/**
 * Views a portfolio: its holdings and its account's {@code GOVT} balance (FR-003). A read that never changes
 * state; it needs no price lookup.
 */
public interface GetPortfolioPort {

    /**
     * @throws PortfolioNotFoundException if the portfolio does not exist
     */
    PortfolioView getPortfolio(GetPortfolioQuery query);
}
