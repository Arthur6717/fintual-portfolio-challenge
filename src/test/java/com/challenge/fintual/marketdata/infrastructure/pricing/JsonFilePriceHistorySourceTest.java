package com.challenge.fintual.marketdata.infrastructure.pricing;

import com.challenge.fintual.marketdata.domain.PriceHistory;
import com.challenge.fintual.marketdata.infrastructure.config.MarketDataProperties;
import com.challenge.fintual.marketdata.testsupport.FixedStockCatalog;
import com.challenge.fintual.marketdata.testsupport.MarketDataPropertiesFixture;
import com.challenge.fintual.shared.infrastructure.config.SimulationProperties;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.DefaultResourceLoader;
import org.springframework.core.io.Resource;
import org.springframework.core.io.ResourceLoader;

import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

class JsonFilePriceHistorySourceTest {

    private static final String JSON = """
            {
              "AAPL": [{ "date": "2026-12-25", "close": 97.50 }, { "date": "2026-12-26", "close": 100.00 }],
              "MSFT": [{ "date": "2026-12-26", "close": 410.25 }]
            }
            """;
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-27T10:00:00Z"), ZoneOffset.UTC);

    private final LatencySimulator latency = mock(LatencySimulator.class);
    private final CountingResource resource = new CountingResource(JSON);
    private final MarketDataProperties readOnly = MarketDataPropertiesFixture.defaults()
            .historyLatency(100, 1000)
            .file("classpath:test-history.json", false)
            .build();

    @Test
    void shouldReturnTheHistoryOfTheTickerWhenTheFileHasIt() {
        JsonFilePriceHistorySource source = readOnlySource();

        PriceHistory aapl = source.load("AAPL");

        assertThat(aapl.ticker()).isEqualTo("AAPL");
        assertThat(aapl.closes()).hasSize(2);
        assertThat(aapl.lastClose()).contains(new BigDecimal("100.00"));
        assertThat(source.load("MSFT").lastClose()).contains(new BigDecimal("410.25"));
    }

    @Test
    void shouldParseTheFileOnceWhenReadManyTimes() {
        JsonFilePriceHistorySource source = readOnlySource();

        source.load("AAPL");
        source.load("MSFT");
        source.load("AAPL");

        assertThat(resource.opens.get()).isEqualTo(1);
    }

    @Test
    void shouldNotParseTheFileWhenNothingIsReadYet() {
        readOnlySource();

        assertThat(resource.opens.get()).isZero();
    }

    @Test
    void shouldSimulateTheHistoryLatencyWhenEveryReadHappens() {
        JsonFilePriceHistorySource source = readOnlySource();

        source.load("AAPL");
        source.load("AAPL");

        verify(latency, times(2)).simulate(readOnly.priceHistory().latencyMs());
    }

    @Test
    void shouldReturnAnEmptyHistoryWhenTheTickerIsMissingFromTheFile() {
        PriceHistory history = readOnlySource().load("NVDA");

        assertThat(history.ticker()).isEqualTo("NVDA");
        assertThat(history.isEmpty()).isTrue();
    }

    @Test
    void shouldFailWhenGenerationIsOffAndTheFileIsMissing() {
        MarketDataProperties properties = MarketDataPropertiesFixture.defaults()
                .file("classpath:marketdata/does-not-exist.json", false)
                .build();

        assertThatThrownBy(() -> new JsonFilePriceHistorySource(properties, generator(properties),
                new DefaultResourceLoader(), latency))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("does-not-exist.json");
    }

    @Test
    void shouldGenerateIntoATempFileWhenNoFileIsConfigured() {
        MarketDataProperties properties = MarketDataPropertiesFixture.defaults().file("", true).build();

        JsonFilePriceHistorySource source = new JsonFilePriceHistorySource(properties, generator(properties),
                new DefaultResourceLoader(), latency);

        assertThat(source.generatedFile()).isPresent();
        assertThat(Files.exists(source.generatedFile().orElseThrow())).isTrue();
        assertThat(source.load("AAPL").closes()).isNotEmpty();
        assertThat(source.load("TSLA").isEmpty()).isTrue();
    }

    @Test
    void shouldGenerateIntoTheConfiguredFileWhenOneIsGiven(@TempDir Path directory) {
        Path target = directory.resolve("nested").resolve("history.json");
        MarketDataProperties properties = MarketDataPropertiesFixture.defaults()
                .file(target.toUri().toString(), true)
                .build();

        JsonFilePriceHistorySource source = new JsonFilePriceHistorySource(properties, generator(properties),
                new DefaultResourceLoader(), latency);

        assertThat(source.generatedFile()).contains(target);
        assertThat(Files.exists(target)).isTrue();
        assertThat(source.load("MSFT").closes()).isNotEmpty();
    }

    @Test
    void shouldNotGenerateWhenGenerationIsOff() {
        PriceHistoryGenerator generator = mock(PriceHistoryGenerator.class);

        JsonFilePriceHistorySource source = new JsonFilePriceHistorySource(readOnly, generator, loaderOf(resource), latency);

        verifyNoInteractions(generator);
        assertThat(source.generatedFile()).isEmpty();
    }

    private JsonFilePriceHistorySource readOnlySource() {
        return new JsonFilePriceHistorySource(readOnly, generator(readOnly), loaderOf(resource), latency);
    }

    private static PriceHistoryGenerator generator(MarketDataProperties properties) {
        return new PriceHistoryGenerator(new FixedStockCatalog("AAPL", "MSFT"), properties,
                new SimulationProperties(42L), CLOCK);
    }

    private static ResourceLoader loaderOf(Resource resource) {
        return new DefaultResourceLoader() {
            @Override
            public Resource getResource(String location) {
                return resource;
            }
        };
    }

    /** An in-memory JSON resource that counts how many times it is opened. */
    private static final class CountingResource extends ByteArrayResource {

        private final AtomicInteger opens = new AtomicInteger();

        CountingResource(String content) {
            super(content.getBytes(StandardCharsets.UTF_8), "test history");
        }

        @Override
        public InputStream getInputStream() throws IOException {
            opens.incrementAndGet();
            return super.getInputStream();
        }

        @Override
        public boolean equals(Object other) {
            return this == other;
        }

        @Override
        public int hashCode() {
            return System.identityHashCode(this);
        }
    }
}
