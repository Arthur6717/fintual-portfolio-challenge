package com.challenge.fintual.marketdata.application.ports.in;

import java.util.Set;

/** @param tickers the tickers to look up; may be empty */
public record FindStocksQuery(Set<String> tickers) {

    public FindStocksQuery {
        tickers = Set.copyOf(tickers);
    }
}
