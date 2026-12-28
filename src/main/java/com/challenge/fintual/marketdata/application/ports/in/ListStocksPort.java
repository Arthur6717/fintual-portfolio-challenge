package com.challenge.fintual.marketdata.application.ports.in;

/** The whole stock catalog (FR-008), used by the startup seeding to pick tickers (NFR-008). */
public interface ListStocksPort {

    StockList listStocks(ListStocksQuery query);
}
