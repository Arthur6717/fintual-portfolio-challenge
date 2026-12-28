package com.challenge.fintual.portfoliomanagement.application.ports.in;

import java.util.Objects;
import java.util.UUID;

/**
 * @param portfolioId the buyer's portfolio
 * @param ticker      a catalog stock; never {@code GOVT}
 * @param quantity    whole shares wanted, positive
 * @param type        how a shortage of units is handled
 */
public record BuyStocksCommand(UUID portfolioId, String ticker, long quantity, OrderType type) {

    public BuyStocksCommand {
        Objects.requireNonNull(portfolioId, "portfolioId");
        Objects.requireNonNull(ticker, "ticker");
        Objects.requireNonNull(type, "type");
    }
}
