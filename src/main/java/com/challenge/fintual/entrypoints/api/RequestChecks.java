package com.challenge.fintual.entrypoints.api;

import com.challenge.fintual.shared.domain.Amounts;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.stream.Collectors;

/**
 * Hand-written input checks used by the controllers before they build a port's command or query
 * ({@code api.md}, "Controllers and DTOs"). Every failure throws {@link InvalidRequestException} (400).
 *
 * <p>These are format checks only. Business rules (e.g. funds, holdings, allocation weights adding up to
 * 100) stay in the domain. Values are returned as received: amounts are <b>never truncated</b> here; an
 * amount with too many decimals is rejected, and the domain normalizes accepted ones to two decimals
 * (FR-005, FR-012; research R9).
 */
public final class RequestChecks {

    private RequestChecks() {
    }

    /** A required field is present. */
    public static <T> T requirePresent(T value, String field) {
        if (value == null) {
            throw new InvalidRequestException(field + " is required");
        }
        return value;
    }

    /** A required text field is present and not blank; returns it trimmed. */
    public static String requireText(String value, String field) {
        if (value == null || value.isBlank()) {
            throw new InvalidRequestException(field + " is required and must not be blank");
        }
        return value.trim();
    }

    /** A field that must not be sent in this case is absent, e.g. {@code type} on a SELL order. */
    public static void requireAbsent(Object value, String field, String condition) {
        if (value != null) {
            throw new InvalidRequestException(field + " must not be sent when " + condition);
        }
    }

    /**
     * A quantity is a positive whole number of shares (shares are never fractional). It is received as a
     * {@link BigDecimal} so a fractional value is rejected instead of being silently cut by the JSON reader.
     */
    public static long requirePositiveWholeQuantity(BigDecimal value, String field) {
        requirePresent(value, field);
        if (value.signum() <= 0 || value.stripTrailingZeros().scale() > 0) {
            throw new InvalidRequestException(field + " must be a positive whole number");
        }
        try {
            return value.longValueExact();
        } catch (ArithmeticException tooLarge) {
            throw new InvalidRequestException(field + " is too large");
        }
    }

    /** A text value is exactly the name of one of the enum's constants (case-sensitive). */
    public static <E extends Enum<E>> E requireKnownValue(String value, Class<E> type, String field) {
        requirePresent(value, field);
        for (E constant : type.getEnumConstants()) {
            if (constant.name().equals(value)) {
                return constant;
            }
        }
        String allowed = Arrays.stream(type.getEnumConstants()).map(Enum::name).collect(Collectors.joining(", "));
        throw new InvalidRequestException(field + " must be one of: " + allowed);
    }

    /** An amount is greater than 0 with at most two decimals, e.g. a deposit (FR-012). */
    public static BigDecimal requirePositiveAmount(BigDecimal value, String field) {
        requirePresent(value, field);
        if (value.signum() <= 0) {
            throw new InvalidRequestException(field + " must be greater than 0");
        }
        return requireAtMostTwoDecimals(value, field);
    }

    /** An amount is 0 or more with at most two decimals, e.g. an initial balance (FR-001). */
    public static BigDecimal requireNonNegativeAmount(BigDecimal value, String field) {
        requirePresent(value, field);
        if (value.signum() < 0) {
            throw new InvalidRequestException(field + " must not be negative");
        }
        return requireAtMostTwoDecimals(value, field);
    }

    private static BigDecimal requireAtMostTwoDecimals(BigDecimal value, String field) {
        if (!Amounts.hasAtMostTwoDecimals(value)) {
            throw new InvalidRequestException(field + " must have at most " + Amounts.SCALE + " decimals");
        }
        return value;
    }
}
