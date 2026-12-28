package com.challenge.fintual.portfoliomanagement.application.ports.in;

/**
 * Creates the single, empty portfolio of a new account (FR-001, FR-003). Called by Investors while creating an
 * investor, right after the account is opened.
 */
public interface CreatePortfolioPort {

    CreatedPortfolio createPortfolio(CreatePortfolioCommand command);
}
