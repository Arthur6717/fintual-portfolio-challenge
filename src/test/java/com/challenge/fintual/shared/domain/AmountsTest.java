package com.challenge.fintual.shared.domain;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AmountsTest {

    @ParameterizedTest
    @CsvSource({
            "1.999, 1.99",
            "-1.999, -1.99",
            "10.555, 10.55",
            "0.009, 0.00",
            "7, 7.00",
            "3.1, 3.10"
    })
    void shouldTruncateToTwoDecimalsWhenAmountHasMoreDecimals(String input, String expected) {
        BigDecimal result = Amounts.truncate(new BigDecimal(input));

        assertThat(result).isEqualTo(new BigDecimal(expected));
        assertThat(result.scale()).isEqualTo(2);
    }

    @Test
    void shouldKeepTenDecimalsTruncatedWhenDivisionIsNotExact() {
        BigDecimal result = Amounts.divide(new BigDecimal("100"), new BigDecimal("3"));

        assertThat(result).isEqualTo(new BigDecimal("33.3333333333"));
        assertThat(result.scale()).isEqualTo(10);
    }

    @Test
    void shouldTruncateInsteadOfRoundingWhenDivisionWouldRoundUp() {
        // 2 / 3 = 0.666..., which rounding would turn into ...7.
        BigDecimal result = Amounts.divide(new BigDecimal("2"), new BigDecimal("3"));

        assertThat(result).isEqualTo(new BigDecimal("0.6666666666"));
    }

    @Test
    void shouldThrowWhenDivisorIsZero() {
        assertThatThrownBy(() -> Amounts.divide(BigDecimal.TEN, new BigDecimal("0.00")))
                .isInstanceOf(ArithmeticException.class);
    }

    @ParameterizedTest
    @CsvSource({
            "5, 5",
            "5.00, 5",
            "5.0000000001, 5",
            "5.9999999999, 5",
            "0, 0",
            "0.5, 0"
    })
    void shouldRoundDownToWholeSharesWhenBuying(String input, long expected) {
        assertThat(Amounts.wholeSharesDown(new BigDecimal(input))).isEqualTo(expected);
    }

    @ParameterizedTest
    @CsvSource({
            "5, 5",
            "5.00, 5",
            "5.0000000001, 6",
            "5.9999999999, 6",
            "0, 0",
            "0.0000000001, 1"
    })
    void shouldRoundUpToWholeSharesWhenSelling(String input, long expected) {
        assertThat(Amounts.wholeSharesUp(new BigDecimal(input))).isEqualTo(expected);
    }

    @Test
    void shouldRejectNegativeShareQuantitiesWhenConvertingToWholeShares() {
        assertThatThrownBy(() -> Amounts.wholeSharesDown(new BigDecimal("-0.5")))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> Amounts.wholeSharesUp(new BigDecimal("-0.5")))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @ParameterizedTest
    @CsvSource({
            "10.50, true",
            "10.500, true",
            "10.5, true",
            "1000, true",
            "1E+3, true",
            "0, true",
            "10.555, false",
            "0.001, false"
    })
    void shouldCountOnlySignificantDecimalsWhenCheckingPrecision(String input, boolean expected) {
        assertThat(Amounts.hasAtMostTwoDecimals(new BigDecimal(input))).isEqualTo(expected);
    }

    @ParameterizedTest
    @CsvSource({
            "1000, 1000.00",
            "10.500, 10.50",
            "10.5, 10.50",
            "1E+3, 1000.00",
            "0, 0.00"
    })
    void shouldNormalizeToScaleTwoWhenAmountHasAtMostTwoDecimals(String input, String expected) {
        BigDecimal result = Amounts.normalize(new BigDecimal(input));

        assertThat(result).isEqualTo(new BigDecimal(expected));
        assertThat(result.toPlainString()).isEqualTo(expected);
    }

    @Test
    void shouldRefuseToNormalizeWhenAmountHasMoreThanTwoDecimals() {
        assertThatThrownBy(() -> Amounts.normalize(new BigDecimal("10.555")))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void shouldRejectNullWhenAnyOperationReceivesIt() {
        assertThatThrownBy(() -> Amounts.truncate(null)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> Amounts.divide(null, BigDecimal.ONE)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> Amounts.divide(BigDecimal.ONE, null)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> Amounts.normalize(null)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> Amounts.hasAtMostTwoDecimals(null)).isInstanceOf(NullPointerException.class);
    }
}
