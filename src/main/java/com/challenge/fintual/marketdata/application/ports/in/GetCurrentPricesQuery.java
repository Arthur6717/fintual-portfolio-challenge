package com.challenge.fintual.marketdata.application.ports.in;

import java.util.Set;

/** @param tickers the stocks to price; may be empty */
public record GetCurrentPricesQuery(Set<String> tickers) {

    public GetCurrentPricesQuery {
        tickers = Set.copyOf(tickers);
    }
}
