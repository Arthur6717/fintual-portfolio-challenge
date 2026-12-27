package com.challenge.fintual.marketdata.infrastructure.pricing;

import com.challenge.fintual.marketdata.application.ports.out.LastClosePriceProvider;
import com.challenge.fintual.marketdata.domain.PriceHistory;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;

/**
 * The last close of several tickers (FR-009), read through the LRU history cache (NFR-010).
 *
 * <p>Every ticker is requested from the cache at once; the cache loads misses in parallel on the Market Data
 * executor (NFR-003), so N cold tickers cost about one history latency. Tickers without history are omitted.
 * After a current-price call for the same tickers (as in the rebalance, FR-007) every read is a hit.
 */
@Component
public class CachedLastClosePriceProvider implements LastClosePriceProvider {

    private final LruPriceHistoryCache cache;

    public CachedLastClosePriceProvider(LruPriceHistoryCache cache) {
        this.cache = cache;
    }

    @Override
    public Map<String, BigDecimal> lastCloses(Set<String> tickers) {
        Map<String, CompletableFuture<PriceHistory>> pending = new LinkedHashMap<>();
        for (String ticker : tickers) {
            pending.put(ticker, cache.get(ticker));
        }
        Map<String, BigDecimal> closes = new HashMap<>();
        Futures.joinAll(pending).forEach((ticker, history) -> history.lastClose()
                .ifPresent(close -> closes.put(ticker, close)));
        return Map.copyOf(closes);
    }
}
