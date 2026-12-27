package com.challenge.fintual.marketdata.domain;

import com.challenge.fintual.shared.domain.Tickers;

import java.util.Objects;
import java.util.UUID;

/**
 * A market instrument of the stock catalog: one NASDAQ-100 constituent (FR-008; NFR-004).
 *
 * <p>{@code Stock} is the instrument owned by Market Data and shared by every investor. An investor's
 * position in a portfolio is a {@code Holding} in Portfolio Management, which refers to the stock only by
 * its ticker. The catalog is fixed while the service runs.
 */
public final class Stock {

    private final UUID id;
    private final String ticker;

    /**
     * A new catalog stock with a fresh id.
     *
     * @throws IllegalArgumentException if the ticker is blank, contains whitespace or is {@code GOVT}, the debt
     *                                  fund, which is never a stock (FR-004, FR-007)
     */
    public Stock(String ticker) {
        Objects.requireNonNull(ticker, "ticker");
        if (ticker.isBlank() || !ticker.strip().equals(ticker) || ticker.chars().anyMatch(Character::isWhitespace)) {
            throw new IllegalArgumentException("Invalid ticker: '" + ticker + "'");
        }
        if (Tickers.GOVT.equals(ticker)) {
            throw new IllegalArgumentException(Tickers.GOVT + " is the debt fund, never a stock");
        }
        this.id = UUID.randomUUID();
        this.ticker = ticker;
    }

    public UUID id() {
        return id;
    }

    public String ticker() {
        return ticker;
    }

    @Override
    public String toString() {
        return "Stock[" + ticker + "]";
    }
}
