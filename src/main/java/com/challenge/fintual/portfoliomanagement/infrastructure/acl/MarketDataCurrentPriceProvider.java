package com.challenge.fintual.portfoliomanagement.infrastructure.acl;

import com.challenge.fintual.marketdata.application.ports.in.GetCurrentPricesPort;
import com.challenge.fintual.marketdata.application.ports.in.GetCurrentPricesQuery;
import com.challenge.fintual.portfoliomanagement.application.ports.out.CurrentPriceProvider;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.Map;
import java.util.Set;

/**
 * {@link CurrentPriceProvider} over Market Data's Current Price (FR-006), in one batch call. Market Data runs
 * the per-ticker lookups in parallel; this context stays sequential (architecture.md, "Parallel execution").
 *
 * <p>Callers check the tickers through {@code StockCatalog} first, so Market Data's unknown-stock rejection
 * does not arise here. A missing price history ({@code PriceUnavailableException}) is a Market Data
 * {@code DomainException} and propagates as is (422; research R14).
 */
@Component
public class MarketDataCurrentPriceProvider implements CurrentPriceProvider {

    private final GetCurrentPricesPort getCurrentPrices;

    public MarketDataCurrentPriceProvider(GetCurrentPricesPort getCurrentPrices) {
        this.getCurrentPrices = getCurrentPrices;
    }

    @Override
    public Map<String, BigDecimal> currentPrices(Set<String> tickers) {
        return getCurrentPrices.getCurrentPrices(new GetCurrentPricesQuery(tickers)).prices();
    }
}
