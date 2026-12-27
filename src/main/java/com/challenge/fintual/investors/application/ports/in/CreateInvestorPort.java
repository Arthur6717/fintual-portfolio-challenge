package com.challenge.fintual.investors.application.ports.in;

import com.challenge.fintual.investors.domain.exceptions.InvalidInvestorException;

/**
 * Creates an investor with its single account, holding the initial balance in {@code GOVT}, and that
 * account's single, empty portfolio (FR-001, FR-002, FR-003).
 */
public interface CreateInvestorPort {

    /**
     * @return the ids of the investor, its account and its portfolio
     * @throws InvalidInvestorException if the name is blank; nothing is created
     * @throws com.challenge.fintual.shared.domain.exceptions.DomainException from Accounts when the initial
     *         balance is negative or has more than two decimals; nothing is created
     */
    CreatedInvestor createInvestor(CreateInvestorCommand command);
}
