package com.challenge.fintual.portfoliomanagement.infrastructure.acl;

import com.challenge.fintual.marketdata.application.ports.in.GetLastClosePricesPort;
import com.challenge.fintual.marketdata.application.ports.in.GetLastClosePricesQuery;
import com.challenge.fintual.portfoliomanagement.application.ports.out.LastClosePriceProvider;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.Map;
import java.util.Set;

/**
 * {@link LastClosePriceProvider} over Market Data's Last Close Price (FR-009), in one batch call through the
 * price-history cache (NFR-010). The rebalance asks for current prices first, which warms the cache, so this
 * call is normally a hit.
 */
@Component
public class MarketDataLastClosePriceProvider implements LastClosePriceProvider {

    private final GetLastClosePricesPort getLastClosePrices;

    public MarketDataLastClosePriceProvider(GetLastClosePricesPort getLastClosePrices) {
        this.getLastClosePrices = getLastClosePrices;
    }

    @Override
    public Map<String, BigDecimal> lastCloses(Set<String> tickers) {
        return getLastClosePrices.getLastClosePrices(new GetLastClosePricesQuery(tickers)).prices();
    }
}
