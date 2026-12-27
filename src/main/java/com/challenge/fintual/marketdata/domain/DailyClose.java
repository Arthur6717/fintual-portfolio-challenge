package com.challenge.fintual.marketdata.domain;

import com.challenge.fintual.shared.domain.Amounts;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Objects;

/**
 * One closing price of a stock's daily history (FR-008, NFR-002).
 *
 * @param date  the calendar day; weekends and holidays included (FR-009)
 * @param close the closing price, positive, stored with exactly 2 decimals (FR-005)
 */
public record DailyClose(LocalDate date, BigDecimal close) {

    /**
     * @throws IllegalArgumentException if the close is not positive or has more than 2 decimals
     */
    public DailyClose {
        Objects.requireNonNull(date, "date");
        Objects.requireNonNull(close, "close");
        if (close.signum() <= 0) {
            throw new IllegalArgumentException("A close must be positive: " + close.toPlainString());
        }
        close = Amounts.normalize(close);
    }
}
