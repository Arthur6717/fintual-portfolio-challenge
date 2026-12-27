package com.challenge.fintual.investors.infrastructure.acl;

import com.challenge.fintual.investors.application.ports.out.PortfolioCreator;
import com.challenge.fintual.portfoliomanagement.application.ports.in.CreatePortfolioCommand;
import com.challenge.fintual.portfoliomanagement.application.ports.in.CreatePortfolioPort;
import org.springframework.stereotype.Component;

import java.util.UUID;

/**
 * {@link PortfolioCreator} over Portfolio Management's {@link CreatePortfolioPort} (architecture.md, "Between
 * contexts").
 */
@Component
public class PortfolioManagementPortfolioCreator implements PortfolioCreator {

    private final CreatePortfolioPort createPortfolio;

    public PortfolioManagementPortfolioCreator(CreatePortfolioPort createPortfolio) {
        this.createPortfolio = createPortfolio;
    }

    @Override
    public UUID create(UUID accountId) {
        return createPortfolio.createPortfolio(new CreatePortfolioCommand(accountId)).portfolioId();
    }
}
