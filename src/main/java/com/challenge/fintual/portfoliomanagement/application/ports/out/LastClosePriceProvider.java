package com.challenge.fintual.portfoliomanagement.application.ports.out;

import java.math.BigDecimal;
import java.util.Map;
import java.util.Set;

/**
 * The last closing prices of stocks, owned by Market Data (FR-009), used for the rebalance's price-drop levels
 * (FR-007). Always asked in batch; reads go through Market Data's price-history cache (NFR-010).
 */
public interface LastClosePriceProvider {

    /**
     * @return one last close per ticker that has a price history; tickers without one are absent
     */
    Map<String, BigDecimal> lastCloses(Set<String> tickers);
}
