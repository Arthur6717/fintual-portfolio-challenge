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
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

/** FR-009 and NFR-010: several tickers per call, tickers without history omitted, reads through the cache. */
@Timeout(value = 10, unit = TimeUnit.SECONDS)
class CachedLastClosePriceProviderTest {

    private static final LocalDate DAY = LocalDate.of(2026, 12, 24);

    private final ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor();
    private final Map<String, AtomicInteger> loads = new ConcurrentHashMap<>();
    private final PriceHistorySource source = ticker -> {
        loads.computeIfAbsent(ticker, key -> new AtomicInteger()).incrementAndGet();
        return switch (ticker) {
            case "AAPL" -> new PriceHistory(ticker, List.of(close(DAY, "95.00"), close(DAY.plusDays(2), "100.00")));
            case "MSFT" -> new PriceHistory(ticker, List.of(close(DAY, "410.25")));
            default -> PriceHistory.empty(ticker);
        };
    };
    private final LruPriceHistoryCache cache = new LruPriceHistoryCache(source,
            MarketDataPropertiesFixture.defaults().build(), executor);
    private final CachedLastClosePriceProvider provider = new CachedLastClosePriceProvider(cache);

    @AfterEach
    void closeExecutor() {
        executor.close();
    }

    @Test
    void shouldReturnTheMostRecentCloseOfEachTickerWhenSeveralAreRequested() {
        Map<String, BigDecimal> closes = provider.lastCloses(Set.of("AAPL", "MSFT"));

        assertThat(closes).containsOnly(
                Map.entry("AAPL", new BigDecimal("100.00")),
                Map.entry("MSFT", new BigDecimal("410.25")));
    }

    @Test
    void shouldOmitATickerWhenItHasNoHistory() {
        Map<String, BigDecimal> closes = provider.lastCloses(Set.of("AAPL", "EMPTY"));

        assertThat(closes).containsOnlyKeys("AAPL");
    }

    @Test
    void shouldReadThroughTheCacheWhenTheSameTickersAreRequestedAgain() {
        provider.lastCloses(Set.of("AAPL", "MSFT"));
        provider.lastCloses(Set.of("AAPL", "MSFT"));

        assertThat(loads.get("AAPL").get()).isEqualTo(1);
        assertThat(loads.get("MSFT").get()).isEqualTo(1);
        assertThat(cache.contains("AAPL")).isTrue();
    }

    @Test
    void shouldReturnNoClosesWhenNoTickerIsRequested() {
        assertThat(provider.lastCloses(Set.of())).isEmpty();
    }

    private static DailyClose close(LocalDate date, String close) {
        return new DailyClose(date, new BigDecimal(close));
    }
}
