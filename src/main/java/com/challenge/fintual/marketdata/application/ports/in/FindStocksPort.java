package com.challenge.fintual.marketdata.application.ports.in;

/**
 * Checks tickers against the stock catalog (FR-008), e.g. before an allocation is accepted (FR-011) or an
 * order placed. It never throws for unknown tickers: it reports them.
 */
public interface FindStocksPort {

    FoundStocks findStocks(FindStocksQuery query);
}
