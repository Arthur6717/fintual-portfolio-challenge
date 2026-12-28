package com.challenge.fintual.entrypoints.api;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class RequestChecksTest {

    private enum Side { BUY, SELL }

    // --- required fields ---

    @Test
    void shouldReturnValueWhenRequiredFieldIsPresent() {
        assertThat(RequestChecks.requirePresent("x", "ticker")).isEqualTo("x");
    }

    @Test
    void shouldRejectWhenRequiredFieldIsMissing() {
        assertThatThrownBy(() -> RequestChecks.requirePresent(null, "ticker"))
                .isInstanceOf(InvalidRequestException.class)
                .hasMessageContaining("ticker");
    }

    @Test
    void shouldReturnTrimmedTextWhenRequiredTextIsPresent() {
        assertThat(RequestChecks.requireText("  Ada  ", "name")).isEqualTo("Ada");
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "   "})
    void shouldRejectWhenRequiredTextIsMissingOrBlank(String value) {
        assertThatThrownBy(() -> RequestChecks.requireText(value, "name"))
                .isInstanceOf(InvalidRequestException.class)
                .hasMessageContaining("name");
    }

    @Test
    void shouldAcceptWhenForbiddenFieldIsAbsent() {
        RequestChecks.requireAbsent(null, "type", "side is SELL");
    }

    @Test
    void shouldRejectWhenForbiddenFieldIsPresent() {
        assertThatThrownBy(() -> RequestChecks.requireAbsent("FILL_OR_KILL", "type", "side is SELL"))
                .isInstanceOf(InvalidRequestException.class)
                .hasMessageContaining("type")
                .hasMessageContaining("side is SELL");
    }

    // --- positive whole quantities ---

    @ParameterizedTest
    @ValueSource(strings = {"1", "5", "5.0", "5.00", "9223372036854775807"})
    void shouldReturnQuantityWhenItIsAPositiveWholeNumber(String value) {
        assertThat(RequestChecks.requirePositiveWholeQuantity(new BigDecimal(value), "quantity"))
                .isEqualTo(new BigDecimal(value).longValueExact());
    }

    @ParameterizedTest
    @ValueSource(strings = {"0", "-1", "2.5", "0.1", "9223372036854775808"})
    void shouldRejectWhenQuantityIsNotAPositiveWholeNumber(String value) {
        assertThatThrownBy(() -> RequestChecks.requirePositiveWholeQuantity(new BigDecimal(value), "quantity"))
                .isInstanceOf(InvalidRequestException.class)
                .hasMessageContaining("quantity");
    }

    @Test
    void shouldRejectWhenQuantityIsMissing() {
        assertThatThrownBy(() -> RequestChecks.requirePositiveWholeQuantity(null, "quantity"))
                .isInstanceOf(InvalidRequestException.class)
                .hasMessageContaining("quantity");
    }

    // --- known enum values ---

    @Test
    void shouldReturnEnumConstantWhenValueIsKnown() {
        assertThat(RequestChecks.requireKnownValue("SELL", Side.class, "side")).isEqualTo(Side.SELL);
    }

    @ParameterizedTest
    @ValueSource(strings = {"HOLD", "buy", " BUY", ""})
    void shouldRejectWhenEnumValueIsUnknown(String value) {
        assertThatThrownBy(() -> RequestChecks.requireKnownValue(value, Side.class, "side"))
                .isInstanceOf(InvalidRequestException.class)
                .hasMessageContaining("side")
                .hasMessageContaining("BUY, SELL");
    }

    @Test
    void shouldRejectWhenEnumValueIsMissing() {
        assertThatThrownBy(() -> RequestChecks.requireKnownValue(null, Side.class, "side"))
                .isInstanceOf(InvalidRequestException.class)
                .hasMessageContaining("side");
    }

    // --- amounts > 0 (deposits) ---

    @ParameterizedTest
    @ValueSource(strings = {"0.01", "10.50", "10.500", "1000", "1E+3"})
    void shouldReturnAmountUntouchedWhenPositiveAmountHasAtMostTwoDecimals(String value) {
        BigDecimal amount = new BigDecimal(value);

        assertThat(RequestChecks.requirePositiveAmount(amount, "amount")).isSameAs(amount);
    }

    @ParameterizedTest
    @ValueSource(strings = {"0", "0.00", "-1", "-0.01", "10.555", "0.001"})
    void shouldRejectWhenPositiveAmountIsNotGreaterThanZeroOrHasMoreThanTwoDecimals(String value) {
        assertThatThrownBy(() -> RequestChecks.requirePositiveAmount(new BigDecimal(value), "amount"))
                .isInstanceOf(InvalidRequestException.class)
                .hasMessageContaining("amount");
    }

    @Test
    void shouldRejectWhenPositiveAmountIsMissing() {
        assertThatThrownBy(() -> RequestChecks.requirePositiveAmount(null, "amount"))
                .isInstanceOf(InvalidRequestException.class)
                .hasMessageContaining("amount");
    }

    // --- amounts >= 0 (initial balance) ---

    @ParameterizedTest
    @ValueSource(strings = {"0", "0.00", "1000", "10.500"})
    void shouldReturnAmountUntouchedWhenNonNegativeAmountHasAtMostTwoDecimals(String value) {
        BigDecimal amount = new BigDecimal(value);

        assertThat(RequestChecks.requireNonNegativeAmount(amount, "initialBalance")).isSameAs(amount);
    }

    @ParameterizedTest
    @ValueSource(strings = {"-0.01", "-1000", "10.555"})
    void shouldRejectWhenNonNegativeAmountIsNegativeOrHasMoreThanTwoDecimals(String value) {
        assertThatThrownBy(() -> RequestChecks.requireNonNegativeAmount(new BigDecimal(value), "initialBalance"))
                .isInstanceOf(InvalidRequestException.class)
                .hasMessageContaining("initialBalance");
    }

    @Test
    void shouldRejectWhenNonNegativeAmountIsMissing() {
        assertThatThrownBy(() -> RequestChecks.requireNonNegativeAmount(null, "initialBalance"))
                .isInstanceOf(InvalidRequestException.class)
                .hasMessageContaining("initialBalance");
    }
}
