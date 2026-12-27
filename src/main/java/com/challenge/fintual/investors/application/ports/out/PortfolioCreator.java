package com.challenge.fintual.investors.application.ports.out;

import java.util.UUID;

/** Creates the account's single, empty portfolio in Portfolio Management (FR-003), through an ACL adapter. */
public interface PortfolioCreator {

    /**
     * @return the id of the portfolio created
     */
    UUID create(UUID accountId);
}
