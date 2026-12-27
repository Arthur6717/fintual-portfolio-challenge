package com.challenge.fintual.portfoliomanagement.application.ports.in;

/**
 * @param ticker   the stock held
 * @param quantity whole shares held, always positive
 */
public record HoldingView(String ticker, long quantity) {
}
