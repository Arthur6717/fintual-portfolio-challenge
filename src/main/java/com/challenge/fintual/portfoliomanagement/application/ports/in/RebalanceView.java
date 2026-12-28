package com.challenge.fintual.portfoliomanagement.application.ports.in;

import java.math.BigDecimal;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * The read-only rebalance report (FR-007).
 *
 * @param portfolioId   the portfolio
 * @param investedValue Σ quantity × current price of the stocks held, two decimals; {@code GOVT} never counts
 * @param suggestions   SELL, BUY, HOLD, REVIEW, each by ticker; empty when balanced or when nothing is held
 */
public record RebalanceView(UUID portfolioId, BigDecimal investedValue, List<SuggestionView> suggestions) {

    public RebalanceView {
        Objects.requireNonNull(portfolioId, "portfolioId");
        Objects.requireNonNull(investedValue, "investedValue");
        suggestions = List.copyOf(suggestions);
    }
}
