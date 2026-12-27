package com.challenge.fintual.marketdata.application.usecases;

import com.challenge.fintual.marketdata.application.ports.in.GetLastClosePricesPort;
import com.challenge.fintual.marketdata.application.ports.in.GetLastClosePricesQuery;
import com.challenge.fintual.marketdata.application.ports.in.LastClosePrices;
import com.challenge.fintual.marketdata.application.ports.out.LastClosePriceProvider;
import com.challenge.fintual.marketdata.application.ports.out.StockCatalogRepository;
import com.challenge.fintual.marketdata.domain.exceptions.UnknownStockException;
import com.challenge.fintual.shared.domain.annotations.UseCase;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Map;
import java.util.Set;

/**
 * Last Close Price use case (FR-009): rejects tickers outside the catalog (FR-008), then returns each ticker's
 * most recent close, read through the price history cache (NFR-010). Tickers without history are omitted.
 */
@UseCase
public class GetLastClosePricesUseCase implements GetLastClosePricesPort {

    private static final Logger LOGGER = LoggerFactory.getLogger(GetLastClosePricesUseCase.class);

    private final StockCatalogRepository catalog;
    private final LastClosePriceProvider provider;

    public GetLastClosePricesUseCase(StockCatalogRepository catalog, LastClosePriceProvider provider) {
        this.catalog = catalog;
        this.provider = provider;
    }

    @Override
    public LastClosePrices getLastClosePrices(GetLastClosePricesQuery query) {
        Set<String> unknown = catalog.unknownOf(query.tickers());
        if (!unknown.isEmpty()) {
            LOGGER.debug("Last close prices rejected: unknown stocks {}", unknown);
            throw new UnknownStockException(unknown);
        }
        if (query.tickers().isEmpty()) {
            return new LastClosePrices(Map.of());
        }
        return new LastClosePrices(provider.lastCloses(query.tickers()));
    }
}
