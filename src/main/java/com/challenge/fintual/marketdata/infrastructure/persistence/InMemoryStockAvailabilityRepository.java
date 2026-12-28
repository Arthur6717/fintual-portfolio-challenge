package com.challenge.fintual.marketdata.infrastructure.persistence;

import com.challenge.fintual.marketdata.application.ports.out.StockAvailabilityRepository;
import com.challenge.fintual.marketdata.application.ports.out.StockCatalogRepository;
import com.challenge.fintual.marketdata.domain.Stock;
import com.challenge.fintual.marketdata.domain.StockAvailability;
import com.challenge.fintual.marketdata.infrastructure.config.MarketDataProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.function.Function;

/**
 * The units of every catalog stock, in memory (FR-010, NFR-001). Each stock starts at
 * {@code max-units-per-stock}.
 *
 * <p>Thread safety (NFR-003; research R7): {@link #update} runs the change inside
 * {@link ConcurrentHashMap#compute}, which is atomic per key; this is Market Data's "short internal lock".
 * The change works on a copy and the copy replaces the stored entity, so a failing change leaves the stored
 * units untouched, and readers only ever get copies. The change is a pure domain operation that never calls
 * out, so the lock order (account lock, then this one) cannot form a cycle.
 */
@Repository
public class InMemoryStockAvailabilityRepository implements StockAvailabilityRepository {

    private static final Logger LOGGER = LoggerFactory.getLogger(InMemoryStockAvailabilityRepository.class);

    private final ConcurrentMap<String, StockAvailability> units = new ConcurrentHashMap<>();

    public InMemoryStockAvailabilityRepository(StockCatalogRepository catalog, MarketDataProperties properties) {
        long maxUnits = properties.availability().maxUnitsPerStock();
        for (Stock stock : catalog.findAll()) {
            units.put(stock.ticker(), StockAvailability.full(stock.ticker(), maxUnits));
        }
        LOGGER.info("Stock availability initialized: {} stocks with {} units each", units.size(), maxUnits);
    }

    @Override
    public Optional<StockAvailability> findByTicker(String ticker) {
        return Optional.ofNullable(units.get(ticker)).map(StockAvailability::copy);
    }

    @Override
    public <T> T update(String ticker, Function<StockAvailability, T> change) {
        var result = new Object() {
            T value;
        };
        StockAvailability updated = units.computeIfPresent(ticker, (key, stored) -> {
            StockAvailability copy = stored.copy();
            result.value = change.apply(copy);
            return copy;
        });
        if (updated == null) {
            throw new IllegalArgumentException("No availability for ticker " + ticker);
        }
        return result.value;
    }
}
