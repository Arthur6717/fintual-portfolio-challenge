package com.challenge.fintual.marketdata.application.ports.in;

/**
 * @param available the units left in the market now
 * @param max       the configured maximum per stock ({@code max-units-per-stock}, NFR-009)
 */
public record Availability(long available, long max) {
}
