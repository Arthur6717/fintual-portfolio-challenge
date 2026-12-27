package com.challenge.fintual.marketdata.application.ports.in;

import java.util.Set;

/** @param tickers the stocks whose last close is wanted; may be empty */
public record GetLastClosePricesQuery(Set<String> tickers) {

    public GetLastClosePricesQuery {
        tickers = Set.copyOf(tickers);
    }
}
