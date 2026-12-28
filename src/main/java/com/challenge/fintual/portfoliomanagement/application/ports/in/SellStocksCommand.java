package com.challenge.fintual.portfoliomanagement.application.ports.in;

import java.util.Objects;
import java.util.UUID;

/**
 * @param portfolioId the seller's portfolio
 * @param ticker      a stock it holds
 * @param quantity    whole shares to sell, positive and at most the quantity held
 */
public record SellStocksCommand(UUID portfolioId, String ticker, long quantity) {

    public SellStocksCommand {
        Objects.requireNonNull(portfolioId, "portfolioId");
        Objects.requireNonNull(ticker, "ticker");
    }
}
