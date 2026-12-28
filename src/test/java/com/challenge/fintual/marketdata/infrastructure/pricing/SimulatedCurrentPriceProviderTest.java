package com.challenge.fintual.marketdata.infrastructure.pricing;

import com.challenge.fintual.marketdata.application.ports.out.PriceHistorySource;
import com.challenge.fintual.marketdata.application.ports.out.PriceVariationSource;
import com.challenge.fintual.marketdata.domain.DailyClose;
import com.challenge.fintual.marketdata.domain.PriceHistory;
import com.challenge.fintual.marketdata.domain.exceptions.PriceUnavailableException;
import com.challenge.fintual.marketdata.infrastructure.config.MarketDataProperties;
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
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

/**
 * FR-006, NFR-003, NFR-010 and research R5: per ticker, the price-API latency and the history read run at
 * the same time; tickers run in parallel; current prices are never cached.
 */
@Timeout(value = 10, unit = TimeUnit.SECONDS)
class SimulatedCurrentPriceProviderTest {

    private static final BigDecimal LAST_CLOSE = new BigDecimal("100.00");

    private final ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor();
    private final Map<String, AtomicInteger> loads = new ConcurrentHashMap<>();

    @AfterEach
    void closeExecutor() {
        executor.close();
    }

    @Test
    void shouldCostAboutTheSlowerLatencyNotTheirSumWhenTheTickerIsCold() {
        MarketDataProperties properties = MarketDataPropertiesFixture.defaults()
                .currentPriceLatency(300, 300).historyLatency(300, 300).build();
        LatencySimulator latency = new LatencySimulator();
        SimulatedCurrentPriceProvider provider = provider(properties, latency,
                sleepingSource(latency, properties.priceHistory().latencyMs()), ticker -> BigDecimal.ZERO);

        long started = System.nanoTime();
        Map<String, BigDecimal> prices = provider.currentPrices(Set.of("AAPL"));
        long elapsedMillis = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - started);

        assertThat(prices).containsEntry("AAPL", LAST_CLOSE);
        assertThat(elapsedMillis).isGreaterThanOrEqualTo(300).isLessThan(500);
    }

    @Test
    void shouldFinishWithinTheMaximumLatencyPlusTwentyPercentWhenTenTickersAreCold() {
        MarketDataProperties properties = MarketDataPropertiesFixture.defaults()
                .currentPriceLatency(50, 200).historyLatency(50, 200).build();
        LatencySimulator latency = new LatencySimulator();
        SimulatedCurrentPriceProvider provider = provider(properties, latency,
                sleepingSource(latency, properties.priceHistory().latencyMs()), ticker -> new BigDecimal("1.50"));
        provider.currentPrices(tickers("WARM", 10)); // warms up the JIT and the executor, not these tickers
        Set<String> cold = tickers("COLD", 10);

        long started = System.nanoTime();
        Map<String, BigDecimal> prices = provider.currentPrices(cold);
        long elapsedMillis = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - started);

        assertThat(prices).hasSize(10).containsEntry("COLD0", new BigDecimal("101.50"));
        assertThat(elapsedMillis).as("SC-001: ≤ 200 ms × 1.2").isLessThanOrEqualTo(240);
    }

    @Test
    void shouldDrawAVariationAndPayThePriceLatencyEveryTimeWhenTheSameTickerIsRequestedTwice() {
        MarketDataProperties properties = MarketDataPropertiesFixture.defaults().build();
        LatencySimulator latency = mock(LatencySimulator.class);
        AtomicInteger draws = new AtomicInteger();
        PriceVariationSource variations = ticker -> new BigDecimal(draws.incrementAndGet() == 1 ? "10.00" : "-10.00");
        SimulatedCurrentPriceProvider provider = provider(properties, latency, countingSource(), variations);

        BigDecimal first = provider.currentPrices(Set.of("AAPL")).get("AAPL");
        BigDecimal second = provider.currentPrices(Set.of("AAPL")).get("AAPL");

        assertThat(first).isEqualTo(new BigDecimal("110.00"));
        assertThat(second).isEqualTo(new BigDecimal("90.00"));
        assertThat(draws.get()).isEqualTo(2);
        verify(latency, times(2)).simulate(properties.currentPrice().latencyMs());
        assertThat(loads.get("AAPL").get()).as("the history is cached, the price is not").isEqualTo(1);
    }

    @Test
    void shouldRejectTheRequestWhenATickerHasNoHistory() {
        PriceHistorySource source = ticker -> ticker.equals("EMPTY") ? PriceHistory.empty(ticker) : history(ticker);
        SimulatedCurrentPriceProvider provider = provider(MarketDataPropertiesFixture.defaults().build(),
                mock(LatencySimulator.class), source, ticker -> BigDecimal.ZERO);

        assertThatThrownBy(() -> provider.currentPrices(Set.of("AAPL", "EMPTY")))
                .isInstanceOf(PriceUnavailableException.class)
                .hasMessageContaining("EMPTY")
                .satisfies(e -> assertThat(((PriceUnavailableException) e).tickers()).containsExactly("EMPTY"));
    }

    @Test
    void shouldPropagateTheOriginalFailureWhenAHistoryLoadFails() {
        PriceHistorySource failing = ticker -> {
            throw new IllegalStateException("history store down");
        };
        SimulatedCurrentPriceProvider provider = provider(MarketDataPropertiesFixture.defaults().build(),
                mock(LatencySimulator.class), failing, ticker -> BigDecimal.ZERO);

        assertThatThrownBy(() -> provider.currentPrices(Set.of("AAPL")))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("history store down");
    }

    @Test
    void shouldReturnNoPricesWhenNoTickerIsRequested() {
        SimulatedCurrentPriceProvider provider = provider(MarketDataPropertiesFixture.defaults().build(),
                mock(LatencySimulator.class), countingSource(), ticker -> BigDecimal.ZERO);

        assertThat(provider.currentPrices(Set.of())).isEmpty();
    }

    private SimulatedCurrentPriceProvider provider(MarketDataProperties properties, LatencySimulator latency,
                                                   PriceHistorySource source, PriceVariationSource variations) {
        LruPriceHistoryCache cache = new LruPriceHistoryCache(source, properties, executor);
        return new SimulatedCurrentPriceProvider(cache, variations, latency, properties, executor);
    }

    private PriceHistorySource countingSource() {
        return ticker -> {
            loads.computeIfAbsent(ticker, key -> new AtomicInteger()).incrementAndGet();
            return history(ticker);
        };
    }

    private static PriceHistorySource sleepingSource(LatencySimulator latency, MarketDataProperties.LatencyRange range) {
        return ticker -> {
            latency.simulate(range);
            return history(ticker);
        };
    }

    private static Set<String> tickers(String prefix, int count) {
        return IntStream.range(0, count).mapToObj(i -> prefix + i).collect(Collectors.toSet());
    }

    private static PriceHistory history(String ticker) {
        return new PriceHistory(ticker, List.of(new DailyClose(LocalDate.of(2026, 12, 26), LAST_CLOSE)));
    }
}
