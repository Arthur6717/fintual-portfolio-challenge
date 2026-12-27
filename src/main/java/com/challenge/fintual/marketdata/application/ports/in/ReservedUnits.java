package com.challenge.fintual.marketdata.application.ports.in;

/** @param quantity the units reserved: 0 ≤ quantity ≤ the requested quantity */
public record ReservedUnits(String ticker, long quantity) {
}
