package com.challenge.fintual.portfoliomanagement.application.usecases;

import com.challenge.fintual.portfoliomanagement.application.ports.in.CreatePortfolioCommand;
import com.challenge.fintual.portfoliomanagement.application.ports.in.CreatePortfolioPort;
import com.challenge.fintual.portfoliomanagement.application.ports.in.CreatedPortfolio;
import com.challenge.fintual.portfoliomanagement.application.ports.out.PortfolioRepository;
import com.challenge.fintual.portfoliomanagement.domain.Portfolio;
import com.challenge.fintual.shared.domain.annotations.UseCase;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Creates the empty portfolio of a new account (FR-001, FR-003). It is called once per account, by Investors
 * right after opening that account, so an account never gets a second portfolio.
 */
@UseCase
public class CreatePortfolioUseCase implements CreatePortfolioPort {

    private static final Logger LOGGER = LoggerFactory.getLogger(CreatePortfolioUseCase.class);

    private final PortfolioRepository portfolios;

    public CreatePortfolioUseCase(PortfolioRepository portfolios) {
        this.portfolios = portfolios;
    }

    @Override
    public CreatedPortfolio createPortfolio(CreatePortfolioCommand command) {
        Portfolio portfolio = Portfolio.create(command.accountId());
        portfolios.save(portfolio);
        LOGGER.info("Portfolio created: portfolioId={}, accountId={}", portfolio.id(), portfolio.accountId());
        return new CreatedPortfolio(portfolio.id());
    }
}
