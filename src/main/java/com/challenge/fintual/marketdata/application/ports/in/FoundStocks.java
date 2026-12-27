package com.challenge.fintual.marketdata.application.ports.in;

import java.util.Set;

/**
 * @param known   the tickers in the catalog
 * @param unknown the tickers not in the catalog ({@code GOVT} is always here)
 */
public record FoundStocks(Set<String> known, Set<String> unknown) {

    public FoundStocks {
        known = Set.copyOf(known);
        unknown = Set.copyOf(unknown);
    }
}
