package com.challenge.fintual.marketdata.application.ports.out;

import com.challenge.fintual.marketdata.domain.PriceHistory;

/**
 * The store of daily closing price histories, treated as an external service: each read is slow
 * (NFR-002). Reads go through the LRU cache of NFR-010, so the latency is only paid on a miss.
 */
@FunctionalInterface
public interface PriceHistorySource {

    /**
     * Reads one ticker's history. Slow (simulated latency) and blocking.
     *
     * @return the history, or an empty history when the store has none for the ticker
     */
    PriceHistory load(String ticker);
}
