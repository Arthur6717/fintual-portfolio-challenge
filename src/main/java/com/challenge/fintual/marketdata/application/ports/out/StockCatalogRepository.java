package com.challenge.fintual.marketdata.application.ports.out;

import com.challenge.fintual.marketdata.domain.Stock;

import java.util.Collection;
import java.util.List;
import java.util.SortedSet;
import java.util.TreeSet;

/**
 * The stock catalog: the NASDAQ-100 tickers Market Data offers (FR-008). Fixed while the service runs, and it
 * never contains {@code GOVT}.
 */
public interface StockCatalogRepository {

    /** Whether the ticker is a catalog stock; O(1). */
    boolean contains(String ticker);

    /** Every catalog stock, sorted by ticker. */
    List<Stock> findAll();

    /**
     * The given tickers that are not catalog stocks, sorted; empty when all are known.
     */
    default SortedSet<String> unknownOf(Collection<String> tickers) {
        SortedSet<String> unknown = new TreeSet<>();
        for (String ticker : tickers) {
            if (!contains(ticker)) {
                unknown.add(ticker);
            }
        }
        return unknown;
    }
}
