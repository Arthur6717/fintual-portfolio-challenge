package com.challenge.fintual.portfoliomanagement.application.usecases;

import com.challenge.fintual.marketdata.application.usecases.GetCurrentPricesUseCase;
import com.challenge.fintual.marketdata.application.usecases.GetLastClosePricesUseCase;
import com.challenge.fintual.marketdata.infrastructure.config.MarketDataProperties;
import com.challenge.fintual.marketdata.infrastructure.pricing.CachedLastClosePriceProvider;
import com.challenge.fintual.marketdata.infrastructure.pricing.JsonFilePriceHistorySource;
import com.challenge.fintual.marketdata.infrastructure.pricing.LatencySimulator;
import com.challenge.fintual.marketdata.infrastructure.pricing.LruPriceHistoryCache;
import com.challenge.fintual.marketdata.infrastructure.pricing.PriceHistoryGenerator;
import com.challenge.fintual.marketdata.infrastructure.pricing.RandomPriceVariationSource;
import com.challenge.fintual.marketdata.infrastructure.pricing.SimulatedCurrentPriceProvider;
import com.challenge.fintual.marketdata.testsupport.FixedStockCatalog;
import com.challenge.fintual.marketdata.testsupport.MarketDataPropertiesFixture;
import com.challenge.fintual.portfoliomanagement.application.ports.in.GetRebalanceQuery;
import com.challenge.fintual.portfoliomanagement.application.ports.in.RebalanceView;
import com.challenge.fintual.portfoliomanagement.domain.Portfolio;
import com.challenge.fintual.portfoliomanagement.domain.RebalanceThresholds;
import com.challenge.fintual.portfoliomanagement.domain.TargetAllocation;
import com.challenge.fintual.portfoliomanagement.infrastructure.acl.MarketDataCurrentPriceProvider;
import com.challenge.fintual.portfoliomanagement.infrastructure.acl.MarketDataLastClosePriceProvider;
import com.challenge.fintual.portfoliomanagement.infrastructure.persistence.InMemoryPortfolioRepository;
import com.challenge.fintual.shared.infrastructure.config.SimulationProperties;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.springframework.core.io.DefaultResourceLoader;

import java.math.BigDecimal;
import java.time.Clock;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * SC-002 (NFR-003, NFR-010): with the real Market Data adapters and the default latencies (100–1000 ms for
 * both the price API and the history read), a rebalance over 6 tickers takes at most 2.5 s cold and 1.5 s
 * warm. Prices of all tickers are fetched in one parallel call, and the last closes are then cache hits.
 *
 * <p>Wired by hand in plain JUnit, with no Spring context ({@code testing.md}). The limits already leave
 * margin over the expected ~1.0 s cold and ~1.0 s warm (the price-API latency is paid on every call), so
 * they must not be tightened.
 */
@Timeout(value = 30, unit = TimeUnit.SECONDS)
class RebalancePerformanceTest {

    private static final List<String> TICKERS = List.of("AAPL", "AMZN", "GOOGL", "META", "MSFT", "NVDA");
    private static final long COLD_LIMIT_MS = 2_500;
    private static final long WARM_LIMIT_MS = 1_500;

    private final ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor();

    @AfterEach
    void closeExecutor() {
        executor.close();
    }

    @Test
    void shouldMeetTheColdAndWarmLimitsWhenRebalancingSixTickersWithDefaultLatencies() {
        MarketDataProperties properties = MarketDataPropertiesFixture.defaults()
                .currentPriceLatency(100, 1000).historyLatency(100, 1000).file("", true).build();
        FixedStockCatalog catalog = new FixedStockCatalog(TICKERS.toArray(String[]::new));
        SimulationProperties simulation = new SimulationProperties(42L);
        LatencySimulator latency = new LatencySimulator();
        JsonFilePriceHistorySource source = new JsonFilePriceHistorySource(properties,
                new PriceHistoryGenerator(catalog, properties, simulation, Clock.systemUTC()),
                new DefaultResourceLoader(), latency);
        LruPriceHistoryCache cache = new LruPriceHistoryCache(source, properties, executor);
        GetCurrentPricesUseCase currentPrices = new GetCurrentPricesUseCase(catalog, new SimulatedCurrentPriceProvider(
                cache, new RandomPriceVariationSource(properties, simulation), latency, properties, executor));
        GetLastClosePricesUseCase lastCloses = new GetLastClosePricesUseCase(catalog,
                new CachedLastClosePriceProvider(cache));

        InMemoryPortfolioRepository portfolios = new InMemoryPortfolioRepository();
        Portfolio portfolio = Portfolio.create(UUID.randomUUID());
        portfolio.addStocks("AAPL", 10);
        portfolio.addStocks("MSFT", 5);
        portfolio.addStocks("NVDA", 3);
        portfolio.replaceAllocation(TargetAllocation.of(TICKERS.stream()
                .map(ticker -> new TargetAllocation.Weight(ticker, ticker.equals("NVDA")
                        ? new BigDecimal("16.65") : new BigDecimal("16.67")))
                .toList()));
        portfolios.save(portfolio);
        GetRebalanceUseCase rebalance = new GetRebalanceUseCase(portfolios,
                new MarketDataCurrentPriceProvider(currentPrices), new MarketDataLastClosePriceProvider(lastCloses),
                () -> new RebalanceThresholds(new BigDecimal("5.00"), new BigDecimal("7.00"),
                        new BigDecimal("13.00"), new BigDecimal("20.00")));
        GetRebalanceQuery query = new GetRebalanceQuery(portfolio.id());

        long coldMillis = timeMillis(() -> rebalance.getRebalance(query));
        long warmMillis = timeMillis(() -> rebalance.getRebalance(query));

        assertThat(coldMillis).as("cold rebalance, ms").isLessThanOrEqualTo(COLD_LIMIT_MS);
        assertThat(warmMillis).as("warm rebalance, ms").isLessThanOrEqualTo(WARM_LIMIT_MS);
    }

    private static long timeMillis(Supplier<RebalanceView> action) {
        long started = System.nanoTime();
        RebalanceView view = action.get();
        long elapsed = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - started);
        assertThat(view.investedValue()).isPositive();
        return elapsed;
    }
}
