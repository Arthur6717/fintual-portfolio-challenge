package com.challenge.fintual.portfoliomanagement.application.ports.in;

import java.math.BigDecimal;

/**
 * @param ticker a catalog stock; never {@code GOVT}
 * @param weight its target weight in percent: greater than 0, at most two decimals
 */
public record WeightEntry(String ticker, BigDecimal weight) {
}
