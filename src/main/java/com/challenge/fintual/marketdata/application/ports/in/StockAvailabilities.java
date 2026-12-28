package com.challenge.fintual.marketdata.application.ports.in;

import java.util.Map;

/** @param items the availability of each requested ticker */
public record StockAvailabilities(Map<String, Availability> items) {

    public StockAvailabilities {
        items = Map.copyOf(items);
    }
}
