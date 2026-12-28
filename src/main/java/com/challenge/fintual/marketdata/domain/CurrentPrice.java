package com.challenge.fintual.marketdata.domain;

import com.challenge.fintual.shared.domain.Amounts;

import java.math.BigDecimal;
import java.util.Objects;

/**
 * The current-price rule of FR-006: the last close (FR-009) moved by a random variation.
 *
 * <p>{@code current = truncate(lastClose × (100 + v) / 100)}, truncated to 2 decimals, never rounded (FR-005).
 * This is the challenge's "current price method that receives the last available price": the price is not
 * stored anywhere, it is computed on every request and never cached (NFR-010).
 */
public final class CurrentPrice {

    /** The smallest price there is: one cent. */
    public static final BigDecimal MIN_PRICE = new BigDecimal("0.01");

    private static final BigDecimal HUNDRED = new BigDecimal("100");

    private CurrentPrice() {
    }

    /**
     * Applies a variation to a last close.
     *
     * <p>A price is always positive (SC-008). With the configured bands (|v| ≤ 90.00) and minimum close
     * (default 1.00) the result is at least 0.10; only a tiny last close could truncate to 0.00, so the result
     * is floored at {@link #MIN_PRICE}.
     *
     * @param lastClose        the stock's last close, positive
     * @param variationPercent the variation in percent, greater than -100
     * @return the current price with 2 decimals
     * @throws IllegalArgumentException if the last close is not positive or the variation is -100 or less
     */
    public static BigDecimal apply(BigDecimal lastClose, BigDecimal variationPercent) {
        Objects.requireNonNull(lastClose, "lastClose");
        Objects.requireNonNull(variationPercent, "variationPercent");
        if (lastClose.signum() <= 0) {
            throw new IllegalArgumentException("A last close must be positive: " + lastClose.toPlainString());
        }
        BigDecimal factor = HUNDRED.add(variationPercent);
        if (factor.signum() <= 0) {
            throw new IllegalArgumentException("A variation must be greater than -100%: " + variationPercent.toPlainString());
        }
        BigDecimal price = Amounts.truncate(Amounts.divide(lastClose.multiply(factor), HUNDRED));
        return price.max(MIN_PRICE);
    }
}
