package com.challenge.fintual.marketdata.application.ports.in;

import java.math.BigDecimal;
import java.util.Map;

/** @param prices one current price per requested ticker, with 2 decimals (FR-005, FR-006) */
public record CurrentPrices(Map<String, BigDecimal> prices) {

    public CurrentPrices {
        prices = Map.copyOf(prices);
    }
}
