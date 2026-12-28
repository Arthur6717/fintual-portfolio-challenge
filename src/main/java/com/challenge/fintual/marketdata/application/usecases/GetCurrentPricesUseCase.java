package com.challenge.fintual.marketdata.application.usecases;

import com.challenge.fintual.marketdata.application.ports.in.CurrentPrices;
import com.challenge.fintual.marketdata.application.ports.in.GetCurrentPricesPort;
import com.challenge.fintual.marketdata.application.ports.in.GetCurrentPricesQuery;
import com.challenge.fintual.marketdata.application.ports.out.CurrentPriceProvider;
import com.challenge.fintual.marketdata.application.ports.out.StockCatalogRepository;
import com.challenge.fintual.marketdata.domain.exceptions.UnknownStockException;
import com.challenge.fintual.shared.domain.annotations.UseCase;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Map;
import java.util.Set;

/**
 * Current Price use case (FR-006): rejects tickers outside the catalog (FR-008), then asks the provider, which
 * looks the tickers up in parallel (NFR-003) and applies a fresh variation to each last close.
 *
 * <p>This is the challenge's "current price method that receives the last available price": prices live in
 * Market Data, not in each portfolio, and are requested in batch.
 */
@UseCase
public class GetCurrentPricesUseCase implements GetCurrentPricesPort {

    private static final Logger LOGGER = LoggerFactory.getLogger(GetCurrentPricesUseCase.class);

    private final StockCatalogRepository catalog;
    private final CurrentPriceProvider provider;

    public GetCurrentPricesUseCase(StockCatalogRepository catalog, CurrentPriceProvider provider) {
        this.catalog = catalog;
        this.provider = provider;
    }

    @Override
    public CurrentPrices getCurrentPrices(GetCurrentPricesQuery query) {
        Set<String> unknown = catalog.unknownOf(query.tickers());
        if (!unknown.isEmpty()) {
            LOGGER.debug("Current prices rejected: unknown stocks {}", unknown);
            throw new UnknownStockException(unknown);
        }
        if (query.tickers().isEmpty()) {
            return new CurrentPrices(Map.of());
        }
        return new CurrentPrices(provider.currentPrices(query.tickers()));
    }
}
