package com.challenge.fintual.portfoliomanagement.application.ports.in;

import java.util.Objects;
import java.util.UUID;

/** @param portfolioId the portfolio to view */
public record GetPortfolioQuery(UUID portfolioId) {

    public GetPortfolioQuery {
        Objects.requireNonNull(portfolioId, "portfolioId");
    }
}
