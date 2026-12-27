package com.challenge.fintual.portfoliomanagement.application.ports.in;

import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * The allocation now in force (FR-011).
 *
 * @param portfolioId the portfolio
 * @param weights     the weights in the order given, each with exactly two decimals
 */
public record AllocationView(UUID portfolioId, List<WeightEntry> weights) {

    public AllocationView {
        Objects.requireNonNull(portfolioId, "portfolioId");
        weights = List.copyOf(weights);
    }
}
