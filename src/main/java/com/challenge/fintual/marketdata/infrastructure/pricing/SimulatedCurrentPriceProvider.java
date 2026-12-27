package com.challenge.fintual.marketdata.infrastructure.pricing;

import com.challenge.fintual.marketdata.application.ports.out.CurrentPriceProvider;
import com.challenge.fintual.marketdata.application.ports.out.PriceVariationSource;
import com.challenge.fintual.marketdata.domain.CurrentPrice;
import com.challenge.fintual.marketdata.domain.exceptions.PriceUnavailableException;
import com.challenge.fintual.marketdata.infrastructure.config.MarketDataProperties;
import com.challenge.fintual.marketdata.infrastructure.config.MarketDataProperties.LatencyRange;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.SortedSet;
import java.util.TreeSet;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;

/**
 * Simulates an external price API (FR-006, NFR-003; research R5).
 *
 * <p>For each ticker, in parallel on the Market Data executor, it combines ({@code thenCombine}) two waits that
 * run at the same time: the simulated price-API latency and the history read through the LRU cache (NFR-010).
 * A cold ticker therefore costs about the slower of the two, not their sum, and N tickers cost about the slowest
 * one, not N of them (SC-001). Then {@link CurrentPrice} applies a fresh variation to the last close.
 *
 * <p>Current prices are never cached: every call pays the price latency and draws new variations (NFR-010). The
 * caller sees a synchronous map and never the threads.
 */
@Component
public class SimulatedCurrentPriceProvider implements CurrentPriceProvider {

    private final LruPriceHistoryCache cache;
    private final PriceVariationSource variations;
    private final LatencySimulator latency;
    private final LatencyRange priceLatency;
    private final ExecutorService executor;

    public SimulatedCurrentPriceProvider(LruPriceHistoryCache cache, PriceVariationSource variations,
                                         LatencySimulator latency, MarketDataProperties properties,
                                         ExecutorService executor) {
        this.cache = cache;
        this.variations = variations;
        this.latency = latency;
        this.priceLatency = properties.currentPrice().latencyMs();
        this.executor = executor;
    }

    /**
     * @throws PriceUnavailableException if any ticker has no price history (FR-006; research R14)
     */
    @Override
    public Map<String, BigDecimal> currentPrices(Set<String> tickers) {
        Map<String, CompletableFuture<Optional<BigDecimal>>> pending = new LinkedHashMap<>();
        for (String ticker : tickers) {
            CompletableFuture<Void> priceApiCall = CompletableFuture.runAsync(() -> latency.simulate(priceLatency), executor);
            pending.put(ticker, priceApiCall.thenCombine(cache.get(ticker), (done, history) -> history.lastClose()
                    .map(lastClose -> CurrentPrice.apply(lastClose, variations.variationFor(ticker)))));
        }
        Map<String, BigDecimal> prices = new HashMap<>();
        SortedSet<String> unavailable = new TreeSet<>();
        Futures.joinAll(pending).forEach((ticker, price) -> price.ifPresentOrElse(
                value -> prices.put(ticker, value),
                () -> unavailable.add(ticker)));
        if (!unavailable.isEmpty()) {
            throw new PriceUnavailableException(unavailable);
        }
        return Map.copyOf(prices);
    }
}
