package com.challenge.fintual.marketdata.infrastructure.persistence;

import com.challenge.fintual.marketdata.application.ports.out.StockCatalogRepository;
import com.challenge.fintual.marketdata.domain.Stock;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Repository;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.List;
import java.util.SortedMap;
import java.util.TreeMap;

/**
 * The stock catalog read once at startup from {@value #CATALOG_RESOURCE}: one NASDAQ-100 ticker per line;
 * blank lines and lines starting with {@code #} are ignored (FR-008; spec assumption "NASDAQ-100 catalog").
 *
 * <p>Immutable after construction, so it is thread-safe. A repeated ticker, {@code GOVT} or an empty file fails
 * startup.
 */
@Repository
public class ClasspathStockCatalogRepository implements StockCatalogRepository {

    static final String CATALOG_RESOURCE = "marketdata/nasdaq-100.txt";

    private final SortedMap<String, Stock> stocks;

    public ClasspathStockCatalogRepository() {
        this(new ClassPathResource(CATALOG_RESOURCE));
    }

    ClasspathStockCatalogRepository(Resource resource) {
        SortedMap<String, Stock> loaded = new TreeMap<>();
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(resource.getInputStream(), StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                String ticker = line.strip();
                if (ticker.isEmpty() || ticker.startsWith("#")) {
                    continue;
                }
                if (loaded.putIfAbsent(ticker, new Stock(ticker)) != null) {
                    throw new IllegalStateException("The stock catalog repeats the ticker " + ticker);
                }
            }
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot read the stock catalog " + resource.getDescription(), e);
        }
        if (loaded.isEmpty()) {
            throw new IllegalStateException("The stock catalog " + resource.getDescription() + " is empty");
        }
        this.stocks = Collections.unmodifiableSortedMap(loaded);
    }

    @Override
    public boolean contains(String ticker) {
        return stocks.containsKey(ticker);
    }

    @Override
    public List<Stock> findAll() {
        return List.copyOf(stocks.values());
    }
}
