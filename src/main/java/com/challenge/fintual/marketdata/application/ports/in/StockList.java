package com.challenge.fintual.marketdata.application.ports.in;

import java.util.List;

/** @param tickers every catalog ticker, sorted, without {@code GOVT} */
public record StockList(List<String> tickers) {

    public StockList {
        tickers = List.copyOf(tickers);
    }
}
