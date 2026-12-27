package com.challenge.fintual.portfoliomanagement.application.ports.in;

import java.util.Objects;
import java.util.UUID;

/** @param accountId the account the portfolio belongs to */
public record CreatePortfolioCommand(UUID accountId) {

    public CreatePortfolioCommand {
        Objects.requireNonNull(accountId, "accountId");
    }
}
