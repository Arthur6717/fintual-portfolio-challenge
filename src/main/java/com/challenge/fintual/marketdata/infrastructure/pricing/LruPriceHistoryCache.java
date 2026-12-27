package com.challenge.fintual.marketdata.infrastructure.pricing;

import com.challenge.fintual.marketdata.application.ports.out.PriceHistorySource;
import com.challenge.fintual.marketdata.domain.PriceHistory;
import com.challenge.fintual.marketdata.infrastructure.config.MarketDataProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.locks.ReentrantLock;

/**
 * The LRU cache of price histories (NFR-010; research R6), built only with the JDK.
 *
 * <ul>
 *   <li>A {@link LinkedHashMap} with access order and {@code removeEldestEntry}: past {@code cache.capacity}
 *       tickers, the least recently used one is evicted.</li>
 *   <li>With access order even {@code get} reorders the map, so every map operation, reads included, runs under
 *       one exclusive {@link ReentrantLock}; a read-write lock would not be valid.</li>
 *   <li>The map holds a future per ticker. A miss puts a new future under the lock and loads the history outside
 *       it, on the Market Data executor, so misses for different tickers load in parallel and concurrent misses
 *       for the same ticker share one load.</li>
 *   <li>A failed load removes its own future (only if it is still the mapped one) before failing it, so the
 *       failure is never cached and the next request retries.</li>
 * </ul>
 *
 * <p>Only histories are cached; current prices never are (NFR-010). An in-flight future evicted at capacity
 * still completes for its waiters; a later request loads the ticker again.
 */
@Component
public class LruPriceHistoryCache {

    private static final Logger LOGGER = LoggerFactory.getLogger(LruPriceHistoryCache.class);

    private final PriceHistorySource source;
    private final ExecutorService executor;
    private final ReentrantLock lock = new ReentrantLock();
    private final LinkedHashMap<String, CompletableFuture<PriceHistory>> entries;

    public LruPriceHistoryCache(PriceHistorySource source, MarketDataProperties properties, ExecutorService executor) {
        this.source = source;
        this.executor = executor;
        int capacity = properties.priceHistory().cache().capacity();
        if (capacity <= 0) {
            throw new IllegalArgumentException("The cache capacity must be positive: " + capacity);
        }
        this.entries = new LinkedHashMap<>(16, 0.75f, true) {
            @Override
            protected boolean removeEldestEntry(Map.Entry<String, CompletableFuture<PriceHistory>> eldest) {
                boolean evict = size() > capacity;
                if (evict) {
                    LOGGER.debug("Price history evicted from the cache: {}", eldest.getKey());
                }
                return evict;
            }
        };
    }

    /**
     * The ticker's history, loaded on a miss. Never blocks on the load: the returned future completes when the
     * history is available, or exceptionally when the load fails.
     *
     * <p>Each call returns its own dependent copy of the shared future, so a caller that completes or cancels
     * its future cannot change what the cache holds.
     */
    public CompletableFuture<PriceHistory> get(String ticker) {
        CompletableFuture<PriceHistory> future;
        lock.lock();
        try {
            future = entries.get(ticker);
            if (future != null) {
                return future.copy();
            }
            future = new CompletableFuture<>();
            entries.put(ticker, future);
        } finally {
            lock.unlock();
        }
        LOGGER.debug("Price history cache miss: {}", ticker);
        startLoad(ticker, future);
        return future.copy();
    }

    /** Whether the ticker is in the cache, without refreshing its access order. */
    public boolean contains(String ticker) {
        lock.lock();
        try {
            return entries.containsKey(ticker);
        } finally {
            lock.unlock();
        }
    }

    /** The number of tickers in the cache. */
    public int size() {
        lock.lock();
        try {
            return entries.size();
        } finally {
            lock.unlock();
        }
    }

    private void startLoad(String ticker, CompletableFuture<PriceHistory> future) {
        try {
            executor.execute(() -> load(ticker, future));
        } catch (RejectedExecutionException e) {
            fail(ticker, future, e);
        }
    }

    private void load(String ticker, CompletableFuture<PriceHistory> future) {
        PriceHistory history;
        try {
            history = source.load(ticker);
        } catch (Throwable e) {
            fail(ticker, future, e);
            if (e instanceof Error error) {
                throw error;
            }
            return;
        }
        future.complete(history);
    }

    private void fail(String ticker, CompletableFuture<PriceHistory> future, Throwable cause) {
        lock.lock();
        try {
            entries.remove(ticker, future);
        } finally {
            lock.unlock();
        }
        LOGGER.debug("Price history load failed, not cached: {}", ticker);
        future.completeExceptionally(cause);
    }
}
