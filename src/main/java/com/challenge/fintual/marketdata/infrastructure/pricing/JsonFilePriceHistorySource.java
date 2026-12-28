package com.challenge.fintual.marketdata.infrastructure.pricing;

import com.challenge.fintual.marketdata.application.ports.out.PriceHistorySource;
import com.challenge.fintual.marketdata.domain.PriceHistory;
import com.challenge.fintual.marketdata.infrastructure.config.MarketDataProperties;
import com.challenge.fintual.marketdata.infrastructure.config.MarketDataProperties.PriceHistorySettings;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.core.io.ResourceLoader;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * The price history store, "an external service" (NFR-002; research R2): one JSON file read with a simulated
 * latency per read.
 *
 * <ul>
 *   <li>With {@code generate: true} (the default) the history is generated at startup and written to
 *       {@code file}, or to a new temp file when {@code file} is empty.</li>
 *   <li>With {@code generate: false} (the e2e profile only) {@code file} is read as is; it must exist.</li>
 * </ul>
 *
 * <p>The file is parsed once, on the first read, into an immutable map, so each read is the simulated latency
 * plus an O(1) lookup. A ticker missing from the file has an empty history. The LRU cache (NFR-010) sits in
 * front, so the latency is only paid on a cache miss. Thread-safe: the map is published once and never changes.
 */
@Component
public class JsonFilePriceHistorySource implements PriceHistorySource {

    private static final Logger LOGGER = LoggerFactory.getLogger(JsonFilePriceHistorySource.class);

    private final PriceHistorySettings settings;
    private final LatencySimulator latency;
    private final Resource resource;
    private final Path generatedFile;
    private volatile Map<String, PriceHistory> histories;

    public JsonFilePriceHistorySource(MarketDataProperties properties, PriceHistoryGenerator generator,
                                      ResourceLoader resourceLoader, LatencySimulator latency) {
        this.settings = properties.priceHistory();
        this.latency = latency;
        if (settings.generate()) {
            this.generatedFile = targetFile(settings.file(), resourceLoader);
            List<PriceHistory> generated = generator.generate();
            generator.write(generated, generatedFile);
            LOGGER.info("Price history generated: {} tickers written to {}", generated.size(), generatedFile);
            this.resource = new FileSystemResource(generatedFile);
        } else {
            this.generatedFile = null;
            this.resource = resourceLoader.getResource(settings.file());
            if (!resource.exists()) {
                throw new IllegalStateException("market-data.price-history.file does not exist: " + settings.file());
            }
            LOGGER.info("Price history read as is from {}", settings.file());
        }
    }

    @Override
    public PriceHistory load(String ticker) {
        latency.simulate(settings.latencyMs());
        PriceHistory history = histories().get(ticker);
        return history != null ? history : PriceHistory.empty(ticker);
    }

    /** The file this source generated at startup; empty when it reads a fixed file as is. */
    public Optional<Path> generatedFile() {
        return Optional.ofNullable(generatedFile);
    }

    /** Parses the file once, on first use (double-checked on a volatile field). */
    private Map<String, PriceHistory> histories() {
        Map<String, PriceHistory> loaded = histories;
        if (loaded == null) {
            synchronized (this) {
                loaded = histories;
                if (loaded == null) {
                    loaded = parse();
                    histories = loaded;
                }
            }
        }
        return loaded;
    }

    private Map<String, PriceHistory> parse() {
        try (InputStream in = resource.getInputStream()) {
            Map<String, PriceHistory> parsed = PriceHistoryJson.read(in);
            LOGGER.debug("Price history parsed: {} tickers from {}", parsed.size(), resource.getDescription());
            return parsed;
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot read the price history " + resource.getDescription(), e);
        }
    }

    private static Path targetFile(String location, ResourceLoader resourceLoader) {
        try {
            if (location.isEmpty()) {
                Path file = Files.createTempFile("price-history-", ".json");
                file.toFile().deleteOnExit();
                return file;
            }
            return resourceLoader.getResource(location).getFile().toPath();
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot prepare the price history file " + location, e);
        }
    }
}
