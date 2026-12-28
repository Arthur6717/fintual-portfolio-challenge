package com.challenge.fintual.accounts.domain;

import com.challenge.fintual.accounts.domain.exceptions.InvalidAmountException;
import com.challenge.fintual.shared.domain.Amounts;

import java.math.BigDecimal;
import java.util.Objects;

/**
 * The checks every amount received by Accounts goes through (FR-001, FR-005, FR-012): too many decimals are
 * rejected, never truncated, and accepted amounts are normalized to exactly two decimals (SC-005).
 */
final class AmountRules {

    private AmountRules() {
    }

    /** An amount greater than 0 with at most two decimals, normalized. */
    static BigDecimal requirePositive(BigDecimal amount, String what) {
        Objects.requireNonNull(amount, what);
        if (amount.signum() <= 0) {
            throw new InvalidAmountException(what + " must be greater than 0: " + amount.toPlainString());
        }
        return normalized(amount, what);
    }

    /** An amount of 0 or more with at most two decimals, normalized. */
    static BigDecimal requireNonNegative(BigDecimal amount, String what) {
        Objects.requireNonNull(amount, what);
        if (amount.signum() < 0) {
            throw new InvalidAmountException(what + " must not be negative: " + amount.toPlainString());
        }
        return normalized(amount, what);
    }

    private static BigDecimal normalized(BigDecimal amount, String what) {
        if (!Amounts.hasAtMostTwoDecimals(amount)) {
            throw new InvalidAmountException(what + " must have at most " + Amounts.SCALE + " decimals: "
                    + amount.toPlainString());
        }
        return Amounts.normalize(amount);
    }
}
