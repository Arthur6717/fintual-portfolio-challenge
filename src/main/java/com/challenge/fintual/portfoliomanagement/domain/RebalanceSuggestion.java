package com.challenge.fintual.portfoliomanagement.domain;

import java.math.BigDecimal;
import java.util.Objects;

/**
 * One line of a {@link RebalanceReport} (FR-007, step 6). Never stored.
 *
 * @param ticker      the stock
 * @param action      what to do with it
 * @param quantity    whole shares to buy or sell; 0 for HOLD and REVIEW
 * @param amount      {@code quantity × current price}, truncated to two decimals; 0.00 for HOLD and REVIEW
 * @param dropPercent the drop of the current price vs. the last close, in percent with two decimals, never
 *                    negative (a rising price counts as 0.00)
 * @param level       the price-drop level that drop falls in
 */
public record RebalanceSuggestion(String ticker, Action action, long quantity, BigDecimal amount,
                                  BigDecimal dropPercent, Level level) {

    /** The suggested action, declared in report order: sells first (FR-007, step 6; research R8). */
    public enum Action { SELL, BUY, HOLD, REVIEW }

    /** The price-drop levels of FR-007, step 5, each "greater than" its threshold. */
    public enum Level { NORMAL, MODERATE, SEVERE, EXTREME }

    public RebalanceSuggestion {
        Objects.requireNonNull(ticker, "ticker");
        Objects.requireNonNull(action, "action");
        Objects.requireNonNull(amount, "amount");
        Objects.requireNonNull(dropPercent, "dropPercent");
        Objects.requireNonNull(level, "level");
    }
}
