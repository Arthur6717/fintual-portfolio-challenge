package com.challenge.fintual.portfoliomanagement.application.ports.in;

import java.math.BigDecimal;

/**
 * One line of the rebalance report (FR-007, step 6).
 *
 * @param ticker      the stock
 * @param action      what to do with it
 * @param quantity    whole shares; 0 for HOLD and REVIEW
 * @param amount      {@code quantity × current price}, truncated to two decimals; 0.00 for HOLD and REVIEW
 * @param dropPercent the drop vs. the last close, two decimals, never negative
 * @param level       the drop's level
 */
public record SuggestionView(String ticker, RebalanceAction action, long quantity, BigDecimal amount,
                             BigDecimal dropPercent, DropLevel level) {
}
