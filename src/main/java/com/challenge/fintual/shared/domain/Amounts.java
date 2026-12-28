package com.challenge.fintual.shared.domain;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;

/**
 * Money, percentage and share-quantity arithmetic shared by every context (FR-005).
 *
 * <p>Rules, kept in this single place so no other class calls {@code setScale} or rounds:
 * <ul>
 *   <li>Stored and returned amounts have exactly {@value #SCALE} decimals.</li>
 *   <li>Extra decimals are always <b>truncated</b> ({@link RoundingMode#DOWN}), never rounded (FR-005).</li>
 *   <li>Divisions keep {@value #DIVISION_SCALE} intermediate decimals, also truncated, so precision is not
 *       lost between steps; only the final amount is truncated to {@value #SCALE} decimals.</li>
 *   <li>Shares are whole units, never fractions: buys round the quantity down, sells round it up
 *       (FR-007, step 3).</li>
 * </ul>
 *
 * <p>Pure JDK, stateless and therefore thread-safe.
 */
public final class Amounts {

    /** Decimals of every stored and returned amount (FR-005). */
    public static final int SCALE = 2;

    /** Decimals kept by {@link #divide(BigDecimal, BigDecimal)} for intermediate results. */
    public static final int DIVISION_SCALE = 10;

    private Amounts() {
    }

    /**
     * Truncates an amount to {@value #SCALE} decimals (FR-005): {@code 1.999 → 1.99}, {@code -1.999 → -1.99}.
     *
     * @param amount any amount
     * @return the amount with exactly {@value #SCALE} decimals, extra decimals dropped
     */
    public static BigDecimal truncate(BigDecimal amount) {
        return Objects.requireNonNull(amount, "amount").setScale(SCALE, RoundingMode.DOWN);
    }

    /**
     * Divides keeping {@value #DIVISION_SCALE} decimals, truncated: {@code 100 / 3 → 33.3333333333}.
     *
     * <p>Unlike {@link BigDecimal#divide(BigDecimal)}, it never throws on non-terminating results. A zero
     * divisor (e.g. an invested value of 0) is a caller error: the caller handles that case before dividing
     * (FR-007 edge cases).
     *
     * @throws ArithmeticException if {@code divisor} is zero
     */
    public static BigDecimal divide(BigDecimal dividend, BigDecimal divisor) {
        Objects.requireNonNull(dividend, "dividend");
        Objects.requireNonNull(divisor, "divisor");
        if (divisor.signum() == 0) {
            throw new ArithmeticException("Division by zero: the caller must handle a zero divisor first");
        }
        return dividend.divide(divisor, DIVISION_SCALE, RoundingMode.DOWN);
    }

    /**
     * Whole shares that fit in a fractional quantity, rounding down; used for buys, so the amount spent
     * never exceeds the target (FR-007, step 3). {@code 5.9999999999 → 5}.
     *
     * @throws IllegalArgumentException if the quantity is negative
     */
    public static long wholeSharesDown(BigDecimal quantity) {
        return requireNonNegative(quantity).setScale(0, RoundingMode.DOWN).longValueExact();
    }

    /**
     * Whole shares that cover a fractional quantity, rounding up; used for sells, so the position ends at
     * or below the target (FR-007, step 3). {@code 5.0000000001 → 6}.
     *
     * @throws IllegalArgumentException if the quantity is negative
     */
    public static long wholeSharesUp(BigDecimal quantity) {
        return requireNonNegative(quantity).setScale(0, RoundingMode.UP).longValueExact();
    }

    /**
     * Whether an amount has at most {@value #SCALE} significant decimals. Trailing zeros do not count, so
     * {@code 10.50} and {@code 10.500} pass and {@code 10.555} does not (research R9; FR-001, FR-012).
     */
    public static boolean hasAtMostTwoDecimals(BigDecimal amount) {
        return Objects.requireNonNull(amount, "amount").stripTrailingZeros().scale() <= SCALE;
    }

    /**
     * Brings an already-checked amount to exactly {@value #SCALE} decimals without changing its value:
     * {@code 1000 → 1000.00}, {@code 10.500 → 10.50} (SC-005). It never rounds or truncates.
     *
     * @throws IllegalArgumentException if the amount has more than {@value #SCALE} significant decimals
     */
    public static BigDecimal normalize(BigDecimal amount) {
        if (!hasAtMostTwoDecimals(amount)) {
            throw new IllegalArgumentException(
                    "Amount " + amount.toPlainString() + " has more than " + SCALE + " decimals");
        }
        // Exact: no significant digit is dropped, so UNNECESSARY can never throw here.
        return amount.setScale(SCALE, RoundingMode.UNNECESSARY);
    }

    private static BigDecimal requireNonNegative(BigDecimal quantity) {
        Objects.requireNonNull(quantity, "quantity");
        if (quantity.signum() < 0) {
            throw new IllegalArgumentException("Share quantity must not be negative: " + quantity.toPlainString());
        }
        return quantity;
    }
}
