package com.challenge.fintual.investors.application.ports.in;

import java.util.Objects;
import java.util.UUID;

/**
 * One listed investor (FR-013): its ids, so they can be used in the other endpoints, and its name. No balance,
 * holdings or prices.
 *
 * @param investorId  the investor
 * @param name        its name, without surrounding spaces (FR-001)
 * @param accountId   its single account
 * @param portfolioId that account's single portfolio
 */
public record InvestorSummary(UUID investorId, String name, UUID accountId, UUID portfolioId) {

    public InvestorSummary {
        Objects.requireNonNull(investorId, "investorId");
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(accountId, "accountId");
        Objects.requireNonNull(portfolioId, "portfolioId");
    }
}
