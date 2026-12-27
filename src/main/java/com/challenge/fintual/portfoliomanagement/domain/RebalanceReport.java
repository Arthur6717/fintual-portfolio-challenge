package com.challenge.fintual.portfoliomanagement.domain;

import java.math.BigDecimal;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * The output of {@link RebalanceCalculator} (FR-007): a read-only simulation, never stored and never executed.
 *
 * @param portfolioId   the portfolio it was calculated for
 * @param investedValue Σ quantity × current price of the stocks held, two decimals; {@code GOVT} never counts
 * @param suggestions   SELL, then BUY, then HOLD, then REVIEW, each by ticker; empty when balanced or empty
 */
public record RebalanceReport(UUID portfolioId, BigDecimal investedValue, List<RebalanceSuggestion> suggestions) {

    public RebalanceReport {
        Objects.requireNonNull(portfolioId, "portfolioId");
        Objects.requireNonNull(investedValue, "investedValue");
        suggestions = List.copyOf(suggestions);
    }
}
