package com.challenge.fintual.marketdata.domain;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PriceHistoryTest {

    private static final LocalDate DAY = LocalDate.of(2026, 12, 24);

    @Test
    void shouldReturnTheLastEntryWhenTheHistoryHasCloses() {
        PriceHistory history = new PriceHistory("AAPL", List.of(
                close(DAY, "95.00"), close(DAY.plusDays(1), "97.50"), close(DAY.plusDays(2), "100.00")));

        assertThat(history.lastClose()).contains(new BigDecimal("100.00"));
        assertThat(history.isEmpty()).isFalse();
    }

    @Test
    void shouldReturnNoLastCloseWhenTheHistoryIsEmpty() {
        PriceHistory history = PriceHistory.empty("AAPL");

        assertThat(history.lastClose()).isEmpty();
        assertThat(history.isEmpty()).isTrue();
        assertThat(history.ticker()).isEqualTo("AAPL");
    }

    @Test
    void shouldRejectClosesWhenDatesAreNotAscending() {
        List<DailyClose> closes = List.of(close(DAY.plusDays(1), "95.00"), close(DAY, "97.50"));

        assertThatThrownBy(() -> new PriceHistory("AAPL", closes)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void shouldRejectClosesWhenADateRepeats() {
        List<DailyClose> closes = List.of(close(DAY, "95.00"), close(DAY, "97.50"));

        assertThatThrownBy(() -> new PriceHistory("AAPL", closes)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void shouldKeepItsClosesWhenTheSourceListChanges() {
        List<DailyClose> closes = new ArrayList<>(List.of(close(DAY, "95.00")));
        PriceHistory history = new PriceHistory("AAPL", closes);

        closes.add(close(DAY.plusDays(1), "1.00"));

        assertThat(history.closes()).hasSize(1);
        assertThat(history.lastClose()).contains(new BigDecimal("95.00"));
    }

    @Test
    void shouldNormalizeTheCloseToTwoDecimalsWhenCreated() {
        assertThat(new DailyClose(DAY, new BigDecimal("100")).close()).isEqualTo(new BigDecimal("100.00"));
    }

    @Test
    void shouldRejectCloseWhenItIsNotPositiveOrHasMoreThanTwoDecimals() {
        assertThatThrownBy(() -> new DailyClose(DAY, BigDecimal.ZERO)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new DailyClose(DAY, new BigDecimal("1.005"))).isInstanceOf(IllegalArgumentException.class);
    }

    private static DailyClose close(LocalDate date, String close) {
        return new DailyClose(date, new BigDecimal(close));
    }
}
