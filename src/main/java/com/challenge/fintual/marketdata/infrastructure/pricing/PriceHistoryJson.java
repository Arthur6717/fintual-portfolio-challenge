package com.challenge.fintual.marketdata.infrastructure.pricing;

import com.challenge.fintual.marketdata.domain.DailyClose;
import com.challenge.fintual.marketdata.domain.PriceHistory;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The price history file format (research R2): one JSON object keyed by ticker, each value an array of
 * {@code {"date": "YYYY-MM-DD", "close": 123.45}} in ascending date order. Closes are read as exact decimals,
 * never through {@code double} (FR-005).
 */
final class PriceHistoryJson {

    private static final JsonMapper MAPPER = JsonMapper.builder().build();
    private static final TypeReference<Map<String, List<Entry>>> FORMAT = new TypeReference<>() {
    };

    private PriceHistoryJson() {
    }

    /** Writes the histories, in the given order, to {@code out}. */
    static void write(Collection<PriceHistory> histories, OutputStream out) {
        Map<String, List<Entry>> content = new LinkedHashMap<>();
        for (PriceHistory history : histories) {
            content.put(history.ticker(), history.closes().stream()
                    .map(close -> new Entry(close.date().toString(), close.close()))
                    .toList());
        }
        MAPPER.writerWithDefaultPrettyPrinter().writeValue(out, content);
    }

    /** Writes the histories to {@code file}, creating its parent directories. */
    static void write(Collection<PriceHistory> histories, Path file) {
        try {
            if (file.getParent() != null) {
                Files.createDirectories(file.getParent());
            }
            try (OutputStream out = Files.newOutputStream(file)) {
                write(histories, out);
            }
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot write the price history to " + file, e);
        }
    }

    /** Parses a whole file into an immutable map keyed by ticker, for O(1) lookups. */
    static Map<String, PriceHistory> read(InputStream in) {
        Map<String, List<Entry>> content = MAPPER.readValue(in, FORMAT);
        Map<String, PriceHistory> histories = new HashMap<>();
        content.forEach((ticker, entries) -> histories.put(ticker, new PriceHistory(ticker, entries.stream()
                .map(entry -> new DailyClose(LocalDate.parse(entry.date()), entry.close()))
                .toList())));
        return Map.copyOf(histories);
    }

    static Map<String, PriceHistory> read(Path file) {
        try (InputStream in = Files.newInputStream(file)) {
            return read(in);
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot read the price history " + file, e);
        }
    }

    /** One close as stored in the file. */
    record Entry(String date, BigDecimal close) {
    }
}
