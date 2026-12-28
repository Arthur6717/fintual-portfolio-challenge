package com.challenge.fintual.marketdata.infrastructure.pricing;

import com.challenge.fintual.marketdata.application.ports.out.PriceHistorySource;
import com.challenge.fintual.marketdata.domain.DailyClose;
import com.challenge.fintual.marketdata.domain.PriceHistory;
import com.challenge.fintual.marketdata.testsupport.MarketDataPropertiesFixture;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * NFR-010 mandatory cases (testing.md): hit, miss, eviction at capacity + 1, access order refreshed by a
 * read, a single load per ticker under concurrent misses (SC-003), parallel loads of different tickers and
 * failed loads never cached. Every test has a timeout, so a deadlock fails instead of hanging.
 */
@Timeout(value = 10, unit = TimeUnit.SECONDS)
class LruPriceHistoryCacheTest {

    private final ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor();
    private final CountingSource source = new CountingSource();

    @AfterEach
    void closeExecutor() {
        executor.close();
    }

    @Test
    void shouldLoadFromTheSourceWhenTheTickerIsNotCached() {
        LruPriceHistoryCache cache = cache(3);

        PriceHistory history = cache.get("AAPL").join();

        assertThat(history.ticker()).isEqualTo("AAPL");
        assertThat(source.loads("AAPL")).isEqualTo(1);
        assertThat(cache.contains("AAPL")).isTrue();
    }

    @Test
    void shouldNotLoadAgainWhenTheTickerIsCached() {
        LruPriceHistoryCache cache = cache(3);
        PriceHistory first = cache.get("AAPL").join();

        PriceHistory second = cache.get("AAPL").join();

        assertThat(second).isSameAs(first);
        assertThat(source.loads("AAPL")).isEqualTo(1);
    }

    @Test
    void shouldEvictExactlyTheLeastRecentlyUsedTickerWhenCapacityIsExceeded() {
        LruPriceHistoryCache cache = cache(3);
        loadAll(cache, "AAPL", "MSFT", "NVDA");

        cache.get("META").join();

        assertThat(cache.size()).isEqualTo(3);
        assertThat(cache.contains("AAPL")).isFalse();
        assertThat(cache.contains("MSFT")).isTrue();
        assertThat(cache.contains("NVDA")).isTrue();
        assertThat(cache.contains("META")).isTrue();
    }

    @Test
    void shouldKeepATickerWhenItWasReadJustBeforeTheEviction() {
        LruPriceHistoryCache cache = cache(3);
        loadAll(cache, "AAPL", "MSFT", "NVDA");
        cache.get("AAPL").join(); // refreshes AAPL: MSFT is now the least recently used

        cache.get("META").join();

        assertThat(cache.contains("AAPL")).isTrue();
        assertThat(cache.contains("MSFT")).isFalse();
        assertThat(source.loads("AAPL")).isEqualTo(1);
    }

    @Test
    void shouldLoadAgainWhenAnEvictedTickerIsRequested() {
        LruPriceHistoryCache cache = cache(1);
        cache.get("AAPL").join();
        cache.get("MSFT").join();

        cache.get("AAPL").join();

        assertThat(source.loads("AAPL")).isEqualTo(2);
    }

    @Test
    void shouldLoadOnceWhenFiftyConcurrentRequestsMissTheSameTicker() throws Exception {
        source.delayMillis = 100;
        LruPriceHistoryCache cache = cache(3);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<PriceHistory>> results = new ArrayList<>();
        try (ExecutorService callers = Executors.newVirtualThreadPerTaskExecutor()) {
            for (int i = 0; i < 50; i++) {
                results.add(callers.submit(() -> {
                    start.await();
                    return cache.get("AAPL").join();
                }));
            }
            start.countDown();
            PriceHistory expected = results.getFirst().get(5, TimeUnit.SECONDS);
            for (Future<PriceHistory> result : results) {
                assertThat(result.get(5, TimeUnit.SECONDS)).isSameAs(expected);
            }
        }

        assertThat(source.loads("AAPL")).isEqualTo(1);
    }

    @Test
    void shouldLoadDifferentTickersInParallelWhenBothMiss() throws Exception {
        // Each load waits until both loads are running: a serial cache would break the barrier.
        CyclicBarrier bothLoading = new CyclicBarrier(2);
        PriceHistorySource blockingSource = ticker -> {
            try {
                bothLoading.await(2, TimeUnit.SECONDS);
            } catch (Exception e) {
                throw new IllegalStateException("loads did not run in parallel", e);
            }
            return history(ticker);
        };
        LruPriceHistoryCache cache = new LruPriceHistoryCache(blockingSource,
                MarketDataPropertiesFixture.defaults().cacheCapacity(3).build(), executor);

        CompletableFuture<PriceHistory> aapl = cache.get("AAPL");
        CompletableFuture<PriceHistory> msft = cache.get("MSFT");

        assertThat(aapl.get(5, TimeUnit.SECONDS).ticker()).isEqualTo("AAPL");
        assertThat(msft.get(5, TimeUnit.SECONDS).ticker()).isEqualTo("MSFT");
    }

    @Test
    void shouldRetryTheLoadWhenThePreviousOneFailed() {
        source.failuresLeft.set(1);
        LruPriceHistoryCache cache = cache(3);

        assertThatThrownBy(() -> cache.get("AAPL").get(5, TimeUnit.SECONDS))
                .isInstanceOf(ExecutionException.class)
                .hasCauseInstanceOf(IllegalStateException.class);
        assertThat(cache.contains("AAPL")).isFalse();

        PriceHistory history = cache.get("AAPL").join();

        assertThat(history.ticker()).isEqualTo("AAPL");
        assertThat(source.loads("AAPL")).isEqualTo(2);
        assertThat(cache.contains("AAPL")).isTrue();
    }

    @Test
    void shouldKeepTheCachedEntryWhenACallerCompletesItsOwnFuture() {
        LruPriceHistoryCache cache = cache(3);
        PriceHistory loaded = cache.get("AAPL").join();

        cache.get("AAPL").completeExceptionally(new IllegalStateException("caller side"));

        assertThat(cache.get("AAPL").join()).isSameAs(loaded);
    }

    @Test
    void shouldRejectCapacityWhenItIsNotPositive() {
        assertThatThrownBy(() -> new LruPriceHistoryCache(source,
                MarketDataPropertiesFixture.defaults().cacheCapacity(0).build(), executor))
                .isInstanceOf(IllegalArgumentException.class);
    }

    private LruPriceHistoryCache cache(int capacity) {
        return new LruPriceHistoryCache(source, MarketDataPropertiesFixture.defaults().cacheCapacity(capacity).build(),
                executor);
    }

    private static void loadAll(LruPriceHistoryCache cache, String... tickers) {
        for (String ticker : tickers) {
            cache.get(ticker).join();
        }
    }

    private static PriceHistory history(String ticker) {
        return new PriceHistory(ticker, List.of(new DailyClose(LocalDate.of(2026, 12, 26), new BigDecimal("100.00"))));
    }

    /** Counts loads per ticker; can be slowed down or made to fail a number of times. */
    private static final class CountingSource implements PriceHistorySource {

        private final Map<String, AtomicInteger> loads = new ConcurrentHashMap<>();
        private final AtomicInteger failuresLeft = new AtomicInteger();
        private volatile long delayMillis;

        @Override
        public PriceHistory load(String ticker) {
            loads.computeIfAbsent(ticker, key -> new AtomicInteger()).incrementAndGet();
            if (delayMillis > 0) {
                try {
                    Thread.sleep(delayMillis);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    throw new IllegalStateException(e);
                }
            }
            if (failuresLeft.getAndUpdate(left -> Math.max(0, left - 1)) > 0) {
                throw new IllegalStateException("simulated load failure");
            }
            return history(ticker);
        }

        int loads(String ticker) {
            AtomicInteger count = loads.get(ticker);
            return count == null ? 0 : count.get();
        }
    }
}
