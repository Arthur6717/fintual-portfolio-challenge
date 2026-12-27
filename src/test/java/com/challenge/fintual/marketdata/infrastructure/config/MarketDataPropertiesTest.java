package com.challenge.fintual.marketdata.infrastructure.config;

import com.challenge.fintual.marketdata.domain.VariationBand;
import com.challenge.fintual.marketdata.infrastructure.config.MarketDataProperties.Band;
import com.challenge.fintual.marketdata.infrastructure.config.MarketDataProperties.CurrentPriceSettings;
import com.challenge.fintual.marketdata.infrastructure.config.MarketDataProperties.LatencyRange;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.core.NestedExceptionUtils;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * NFR-009 and spec US1 scenario 12: every invalid market-data value of contracts/configuration.md fails at
 * binding, so the application does not start; the defaults of {@code application.yaml} bind.
 */
class MarketDataPropertiesTest {

    /** The defaults of {@code application.yaml}, as property values. */
    private static final String[] DEFAULTS = {
            "market-data.availability.max-units-per-stock=100",
            "market-data.current-price.latency-ms.min=100",
            "market-data.current-price.latency-ms.max=1000",
            "market-data.current-price.variation-bands[0].max=7.00",
            "market-data.current-price.variation-bands[0].probability=50",
            "market-data.current-price.variation-bands[1].max=13.00",
            "market-data.current-price.variation-bands[1].probability=20",
            "market-data.current-price.variation-bands[2].max=20.00",
            "market-data.current-price.variation-bands[2].probability=10",
            "market-data.current-price.variation-bands[3].max=90.00",
            "market-data.current-price.variation-bands[3].probability=20",
            "market-data.price-history.latency-ms.min=100",
            "market-data.price-history.latency-ms.max=1000",
            "market-data.price-history.daily-variation-percent.min=-7.00",
            "market-data.price-history.daily-variation-percent.max=7.00",
            "market-data.price-history.starting-price.min=50.00",
            "market-data.price-history.starting-price.max=500.00",
            "market-data.price-history.min-close=1.00",
            "market-data.price-history.cache.capacity=50",
            "market-data.price-history.file=",
    };

    private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
            .withUserConfiguration(PropertiesConfiguration.class)
            .withPropertyValues(DEFAULTS);

    @Test
    void shouldBindTheDefaultsWhenTheConfigurationIsValid() {
        contextRunner.run(context -> {
            assertThat(context).hasNotFailed();
            MarketDataProperties properties = context.getBean(MarketDataProperties.class);
            assertThat(properties.availability().maxUnitsPerStock()).isEqualTo(100);
            assertThat(properties.currentPrice().latencyMs()).isEqualTo(new LatencyRange(100, 1000));
            assertThat(properties.currentPrice().bands()).containsExactly(
                    new VariationBand(new BigDecimal("7.00"), 50),
                    new VariationBand(new BigDecimal("13.00"), 20),
                    new VariationBand(new BigDecimal("20.00"), 10),
                    new VariationBand(new BigDecimal("90.00"), 20));
            assertThat(properties.priceHistory().minClose()).isEqualByComparingTo("1.00");
            assertThat(properties.priceHistory().cache().capacity()).isEqualTo(50);
            assertThat(properties.priceHistory().file()).isEmpty();
            assertThat(properties.priceHistory().generate()).as("generate defaults to true").isTrue();
        });
    }

    @Test
    void shouldBindAReadOnlyFileWhenGenerationIsOff() {
        contextRunner
                .withPropertyValues("market-data.price-history.generate=false",
                        "market-data.price-history.file=classpath:marketdata/price-history-e2e.json")
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    MarketDataProperties.PriceHistorySettings history =
                            context.getBean(MarketDataProperties.class).priceHistory();
                    assertThat(history.generate()).isFalse();
                    assertThat(history.file()).isEqualTo("classpath:marketdata/price-history-e2e.json");
                });
    }

    @ParameterizedTest
    @ValueSource(strings = {
            // availability
            "market-data.availability.max-units-per-stock=0",
            "market-data.availability.max-units-per-stock=-1",
            // current-price latency
            "market-data.current-price.latency-ms.min=-1",
            "market-data.current-price.latency-ms.min=1001",
            // variation bands
            "market-data.current-price.variation-bands[0].probability=40",
            "market-data.current-price.variation-bands[3].max=90.01",
            "market-data.current-price.variation-bands[1].max=7.00",
            "market-data.current-price.variation-bands[0].max=0",
            "market-data.current-price.variation-bands[0].max=7.001",
            "market-data.current-price.variation-bands[0].probability=0,market-data.current-price.variation-bands[1].probability=70",
            // price-history latency
            "market-data.price-history.latency-ms.max=99",
            // daily variation
            "market-data.price-history.daily-variation-percent.min=7.01",
            "market-data.price-history.daily-variation-percent.min=-100",
            "market-data.price-history.daily-variation-percent.max=7.001",
            // starting price and minimum close
            "market-data.price-history.starting-price.min=500.01",
            "market-data.price-history.starting-price.min=0.50",
            "market-data.price-history.starting-price.max=500.001",
            "market-data.price-history.min-close=0",
            "market-data.price-history.min-close=-1.00",
            "market-data.price-history.min-close=0.001",
            // cache
            "market-data.price-history.cache.capacity=0",
            "market-data.price-history.cache.capacity=-5",
            // read-only file without a location
            "market-data.price-history.generate=false",
    })
    void shouldFailAtStartupWhenAValueIsInvalid(String overrides) {
        contextRunner.withPropertyValues(overrides.split(",")).run(context -> {
            assertThat(context).hasFailed();
            Throwable root = NestedExceptionUtils.getRootCause(context.getStartupFailure());
            assertThat(root).isInstanceOf(IllegalArgumentException.class);
        });
    }

    @Test
    void shouldFailAtStartupWhenASectionIsMissing() {
        new ApplicationContextRunner()
                .withUserConfiguration(PropertiesConfiguration.class)
                .withPropertyValues("market-data.availability.max-units-per-stock=100")
                .run(context -> assertThat(context).hasFailed());
    }

    @Test
    void shouldRejectBandsWhenTheListIsEmpty() {
        assertThatThrownBy(() -> new CurrentPriceSettings(new LatencyRange(0, 0), List.of()))
                .isInstanceOf(IllegalArgumentException.class);
        Assertions.assertThatCode(() -> new CurrentPriceSettings(new LatencyRange(0, 0),
                List.of(new Band(new BigDecimal("90.00"), 100)))).doesNotThrowAnyException();
    }

    @EnableConfigurationProperties(MarketDataProperties.class)
    static class PropertiesConfiguration {
    }
}
