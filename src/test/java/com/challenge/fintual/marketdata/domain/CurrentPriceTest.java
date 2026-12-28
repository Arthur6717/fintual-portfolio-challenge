package com.challenge.fintual.marketdata.domain;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CurrentPriceTest {

    @ParameterizedTest
    @CsvSource({
            "100.00, -90.00, 10.00",
            "100.00, -20.00, 80.00",
            "100.00, 0.00, 100.00",
            "100.00, 90.00, 190.00",
            "1.00, -90.00, 0.10",
            "1.00, 90.00, 1.90"
    })
    void shouldApplyTheVariationToTheLastCloseWhenTheVariationIsWithinTheBands(
            String lastClose, String variation, String expected) {
        assertThat(CurrentPrice.apply(new BigDecimal(lastClose), new BigDecimal(variation)))
                .isEqualTo(new BigDecimal(expected));
    }

    @Test
    void shouldTruncateNeverRoundWhenTheResultHasMoreThanTwoDecimals() {
        // 33.33 × 1.0333 = 34.439889 → 34.43; 99.99 × 0.9999 = 99.980001 → 99.98
        assertThat(CurrentPrice.apply(new BigDecimal("33.33"), new BigDecimal("3.33"))).isEqualTo(new BigDecimal("34.43"));
        assertThat(CurrentPrice.apply(new BigDecimal("99.99"), new BigDecimal("-0.01"))).isEqualTo(new BigDecimal("99.98"));
    }

    @Test
    void shouldStayPositiveWhenTheTruncatedResultWouldBeZero() {
        assertThat(CurrentPrice.apply(new BigDecimal("0.01"), new BigDecimal("-90.00"))).isEqualTo(new BigDecimal("0.01"));
    }

    @Test
    void shouldRejectInputsWhenTheyCannotGiveAPrice() {
        assertThatThrownBy(() -> CurrentPrice.apply(BigDecimal.ZERO, BigDecimal.ZERO))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> CurrentPrice.apply(BigDecimal.TEN, new BigDecimal("-100.00")))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
