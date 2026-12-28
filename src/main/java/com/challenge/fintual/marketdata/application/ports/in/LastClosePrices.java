package com.challenge.fintual.marketdata.application.ports.in;

import java.math.BigDecimal;
import java.util.Map;

/** @param prices the last close per ticker; tickers without history are absent (FR-009) */
public record LastClosePrices(Map<String, BigDecimal> prices) {

    public LastClosePrices {
        prices = Map.copyOf(prices);
    }
}
