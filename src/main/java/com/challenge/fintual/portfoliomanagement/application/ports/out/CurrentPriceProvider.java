package com.challenge.fintual.portfoliomanagement.application.ports.out;

import java.math.BigDecimal;
import java.util.Map;
import java.util.Set;

/**
 * Current prices of stocks, owned by Market Data (FR-006). Always asked in batch; the implementation may pay
 * a simulated external latency, so order use cases call it <b>before</b> taking the account lock
 * (architecture.md, "Thread safety").
 */
public interface CurrentPriceProvider {

    /**
     * @param tickers catalog stocks, already checked through {@link StockCatalog}
     * @return one current price per ticker, with two decimals
     */
    Map<String, BigDecimal> currentPrices(Set<String> tickers);
}
