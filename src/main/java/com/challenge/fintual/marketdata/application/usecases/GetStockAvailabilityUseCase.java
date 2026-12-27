package com.challenge.fintual.marketdata.application.usecases;

import com.challenge.fintual.marketdata.application.ports.in.Availability;
import com.challenge.fintual.marketdata.application.ports.in.GetStockAvailabilityPort;
import com.challenge.fintual.marketdata.application.ports.in.GetStockAvailabilityQuery;
import com.challenge.fintual.marketdata.application.ports.in.StockAvailabilities;
import com.challenge.fintual.marketdata.application.ports.out.StockAvailabilityRepository;
import com.challenge.fintual.marketdata.application.ports.out.StockCatalogRepository;
import com.challenge.fintual.marketdata.domain.StockAvailability;
import com.challenge.fintual.marketdata.domain.exceptions.UnknownStockException;
import com.challenge.fintual.shared.domain.annotations.UseCase;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;

/**
 * The units available in the market per stock (FR-010). A read: each ticker's value is a consistent snapshot,
 * though another request may change it right after.
 */
@UseCase
public class GetStockAvailabilityUseCase implements GetStockAvailabilityPort {

    private final StockCatalogRepository catalog;
    private final StockAvailabilityRepository availability;

    public GetStockAvailabilityUseCase(StockCatalogRepository catalog, StockAvailabilityRepository availability) {
        this.catalog = catalog;
        this.availability = availability;
    }

    @Override
    public StockAvailabilities getStockAvailability(GetStockAvailabilityQuery query) {
        Set<String> unknown = catalog.unknownOf(query.tickers());
        if (!unknown.isEmpty()) {
            throw new UnknownStockException(unknown);
        }
        Map<String, Availability> items = new HashMap<>();
        for (String ticker : query.tickers()) {
            StockAvailability stock = availability.findByTicker(ticker)
                    .orElseThrow(() -> new IllegalStateException("Catalog stock without availability: " + ticker));
            items.put(ticker, new Availability(stock.availableUnits(), stock.maxUnits()));
        }
        return new StockAvailabilities(items);
    }
}
