package com.challenge.fintual.portfoliomanagement.application.ports.in;

import java.util.Objects;
import java.util.UUID;

/** @param portfolioId the portfolio to rebalance */
public record GetRebalanceQuery(UUID portfolioId) {

    public GetRebalanceQuery {
        Objects.requireNonNull(portfolioId, "portfolioId");
    }
}
