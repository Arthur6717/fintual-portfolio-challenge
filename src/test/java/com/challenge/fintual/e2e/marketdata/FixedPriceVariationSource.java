package com.challenge.fintual.e2e.marketdata;

import com.challenge.fintual.marketdata.application.ports.out.PriceVariationSource;

import java.math.BigDecimal;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The e2e replacement of Market Data's {@link PriceVariationSource} ({@code testing.md}, "Predictable e2e"):
 * Given steps fix each ticker's variation, and any other ticker gets {@code 0.00}, so its current price
 * equals its last close. Only this port is replaced; the real price adapters, cache and latency still run.
 *
 * <p>It is a singleton shared by every scenario, so a hook resets it before each one. Thread-safe, since
 * the price adapter draws variations from several virtual threads.
 */
public class FixedPriceVariationSource implements PriceVariationSource {

    private static final BigDecimal NO_VARIATION = new BigDecimal("0.00");

    private final Map<String, BigDecimal> variations = new ConcurrentHashMap<>();

    @Override
    public BigDecimal variationFor(String ticker) {
        return variations.getOrDefault(ticker, NO_VARIATION);
    }

    /** Fixes the variation, in percent, of every later current price of {@code ticker}. */
    public void set(String ticker, BigDecimal variationPercent) {
        variations.put(ticker, variationPercent);
    }

    /** Back to {@code 0.00} for every ticker. */
    public void reset() {
        variations.clear();
    }
}
