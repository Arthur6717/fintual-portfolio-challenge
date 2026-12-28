package com.challenge.fintual.portfoliomanagement.infrastructure.acl;

import com.challenge.fintual.marketdata.application.ports.in.FindStocksPort;
import com.challenge.fintual.marketdata.application.ports.in.FindStocksQuery;
import com.challenge.fintual.portfoliomanagement.application.ports.out.StockCatalog;
import org.springframework.stereotype.Component;

import java.util.Set;

/**
 * {@link StockCatalog} over Market Data's {@link FindStocksPort} (FR-008). It reports unknown tickers instead
 * of throwing, so the use cases raise Portfolio Management's own {@code UnknownStockException}: that is how
 * this context translates Market Data's unknown-stock rejection without importing Market Data's domain
 * (architecture.md, "Between contexts").
 */
@Component
public class MarketDataStockCatalog implements StockCatalog {

    private final FindStocksPort findStocks;

    public MarketDataStockCatalog(FindStocksPort findStocks) {
        this.findStocks = findStocks;
    }

    @Override
    public Set<String> unknownOf(Set<String> tickers) {
        return findStocks.findStocks(new FindStocksQuery(tickers)).unknown();
    }
}
