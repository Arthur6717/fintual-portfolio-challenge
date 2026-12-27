package com.challenge.fintual.marketdata.application.usecases;

import com.challenge.fintual.marketdata.application.ports.in.FindStocksPort;
import com.challenge.fintual.marketdata.application.ports.in.FindStocksQuery;
import com.challenge.fintual.marketdata.application.ports.in.FoundStocks;
import com.challenge.fintual.marketdata.application.ports.out.StockCatalogRepository;
import com.challenge.fintual.shared.domain.annotations.UseCase;

import java.util.HashSet;
import java.util.Set;

/**
 * Splits tickers into catalog stocks and unknown ones (FR-008), so other contexts can validate tickers (e.g. an
 * allocation, FR-011) without knowing the catalog. {@code GOVT} is always unknown.
 */
@UseCase
public class FindStocksUseCase implements FindStocksPort {

    private final StockCatalogRepository catalog;

    public FindStocksUseCase(StockCatalogRepository catalog) {
        this.catalog = catalog;
    }

    @Override
    public FoundStocks findStocks(FindStocksQuery query) {
        Set<String> unknown = catalog.unknownOf(query.tickers());
        Set<String> known = new HashSet<>(query.tickers());
        known.removeAll(unknown);
        return new FoundStocks(known, unknown);
    }
}
