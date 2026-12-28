package com.challenge.fintual.investors.application.usecases;

import com.challenge.fintual.investors.application.ports.in.CreateInvestorCommand;
import com.challenge.fintual.investors.application.ports.in.CreateInvestorPort;
import com.challenge.fintual.investors.application.ports.in.CreatedInvestor;
import com.challenge.fintual.investors.application.ports.out.AccountOpener;
import com.challenge.fintual.investors.application.ports.out.InvestorRepository;
import com.challenge.fintual.investors.application.ports.out.PortfolioCreator;
import com.challenge.fintual.investors.domain.Investor;
import com.challenge.fintual.investors.domain.exceptions.InvalidInvestorException;
import com.challenge.fintual.shared.domain.annotations.UseCase;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.UUID;

/**
 * Creates an investor with its account and portfolio (FR-001, FR-002, FR-003), orchestrating the other
 * contexts in a fixed order (data-model.md, "Investor"):
 * <ol>
 *   <li>check the name, so a blank one creates nothing;</li>
 *   <li>open the account with the initial balance (Accounts), which rejects an invalid balance before
 *       anything else is created;</li>
 *   <li>create the empty portfolio of that account (Portfolio Management);</li>
 *   <li>save the investor with both ids.</li>
 * </ol>
 * Once the account is opened, the remaining steps are in-memory operations that cannot fail on valid input.
 * The investor's name is personal data and is never logged (NFR-007).
 */
@UseCase
public class CreateInvestorUseCase implements CreateInvestorPort {

    private static final Logger LOGGER = LoggerFactory.getLogger(CreateInvestorUseCase.class);

    private final InvestorRepository investors;
    private final AccountOpener accountOpener;
    private final PortfolioCreator portfolioCreator;

    public CreateInvestorUseCase(InvestorRepository investors, AccountOpener accountOpener,
                                 PortfolioCreator portfolioCreator) {
        this.investors = investors;
        this.accountOpener = accountOpener;
        this.portfolioCreator = portfolioCreator;
    }

    @Override
    public CreatedInvestor createInvestor(CreateInvestorCommand command) {
        String name;
        try {
            name = Investor.validName(command.name());
        } catch (InvalidInvestorException rejected) {
            LOGGER.info("Investor creation rejected: reason={}", rejected.getMessage());
            throw rejected;
        }
        // Drawn before the account is opened, because the account names its investor.
        UUID investorId = UUID.randomUUID();
        UUID accountId = accountOpener.open(investorId, command.initialBalance());
        UUID portfolioId = portfolioCreator.create(accountId);
        investors.save(Investor.create(investorId, name, accountId, portfolioId));
        LOGGER.info("Investor created: investorId={}, accountId={}, portfolioId={}",
                investorId, accountId, portfolioId);
        return new CreatedInvestor(investorId, accountId, portfolioId);
    }
}
