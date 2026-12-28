package com.challenge.fintual.marketdata.testsupport;

import com.challenge.fintual.marketdata.application.ports.out.StockCatalogRepository;
import com.challenge.fintual.marketdata.domain.Stock;

import java.util.List;
import java.util.Set;
import java.util.TreeSet;

/**
 * A small, fixed stock catalog for unit tests, sorted by ticker like the real one.
 */
public final class FixedStockCatalog implements StockCatalogRepository {

    private final Set<String> tickers;

    public FixedStockCatalog(String... tickers) {
        this.tickers = new TreeSet<>(List.of(tickers));
    }

    @Override
    public boolean contains(String ticker) {
        return tickers.contains(ticker);
    }

    @Override
    public List<Stock> findAll() {
        return tickers.stream().map(Stock::new).toList();
    }
}
