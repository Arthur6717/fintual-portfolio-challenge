package com.challenge.fintual.marketdata.application.ports.in;

import java.util.Set;

/** @param tickers the stocks whose units are wanted; may be empty */
public record GetStockAvailabilityQuery(Set<String> tickers) {

    public GetStockAvailabilityQuery {
        tickers = Set.copyOf(tickers);
    }
}
