package com.challenge.fintual.portfoliomanagement.application.ports.in;

import java.math.BigDecimal;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * A consistent snapshot of a portfolio (FR-003).
 *
 * @param portfolioId the portfolio
 * @param accountId   its account
 * @param holdings    the stocks held, sorted by ticker; {@code GOVT} never appears here
 * @param govtBalance the account's balance, all held in {@code GOVT} (FR-004), with exactly two decimals
 */
public record PortfolioView(UUID portfolioId, UUID accountId, List<HoldingView> holdings, BigDecimal govtBalance) {

    public PortfolioView {
        Objects.requireNonNull(portfolioId, "portfolioId");
        Objects.requireNonNull(accountId, "accountId");
        Objects.requireNonNull(govtBalance, "govtBalance");
        holdings = holdings.stream().sorted(Comparator.comparing(HoldingView::ticker)).toList();
    }
}
