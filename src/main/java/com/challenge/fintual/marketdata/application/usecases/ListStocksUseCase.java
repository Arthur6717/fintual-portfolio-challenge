package com.challenge.fintual.marketdata.application.usecases;

import com.challenge.fintual.marketdata.application.ports.in.ListStocksPort;
import com.challenge.fintual.marketdata.application.ports.in.ListStocksQuery;
import com.challenge.fintual.marketdata.application.ports.in.StockList;
import com.challenge.fintual.marketdata.application.ports.out.StockCatalogRepository;
import com.challenge.fintual.marketdata.domain.Stock;
import com.challenge.fintual.shared.domain.annotations.UseCase;

/**
 * The whole stock catalog, sorted by ticker (FR-008); the startup seeding draws its tickers from it in this
 * order, so a fixed seed gives the same picks (NFR-008).
 */
@UseCase
public class ListStocksUseCase implements ListStocksPort {

    private final StockCatalogRepository catalog;

    public ListStocksUseCase(StockCatalogRepository catalog) {
        this.catalog = catalog;
    }

    @Override
    public StockList listStocks(ListStocksQuery query) {
        return new StockList(catalog.findAll().stream().map(Stock::ticker).sorted().toList());
    }
}
