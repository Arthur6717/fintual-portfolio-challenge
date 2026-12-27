package com.challenge.fintual.portfoliomanagement.application.ports.in;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * @param portfolioId the portfolio that receives the holdings
 * @param holdings    the whole shares to assign per catalog ticker, in the order they are reserved; each
 *                    quantity greater than 0 (checked by the domain)
 */
public record SeedHoldingsCommand(UUID portfolioId, Map<String, Long> holdings) {

    public SeedHoldingsCommand {
        Objects.requireNonNull(portfolioId, "portfolioId");
        Objects.requireNonNull(holdings, "holdings");
        // Map.copyOf would lose the order, which makes the reservations repeatable.
        holdings = Collections.unmodifiableMap(new LinkedHashMap<>(holdings));
    }
}
