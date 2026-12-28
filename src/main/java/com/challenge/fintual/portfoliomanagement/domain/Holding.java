package com.challenge.fintual.portfoliomanagement.domain;

import com.challenge.fintual.shared.domain.Tickers;

import java.util.Objects;
import java.util.UUID;

/**
 * An investor's position in one stock: how many whole shares of it a portfolio holds (FR-003; ubiquitous
 * language, NFR-004).
 *
 * <p><b>Deviation from the challenge statement.</b> The statement has the portfolio hold {@code Stock} objects
 * with a "current price" method. Here a holding refers to its stock <b>only by ticker</b>. Prices, units
 * available and price history belong to Market Data and are shared by every investor: copying them into each
 * portfolio would duplicate that data, let it go stale and couple Portfolio Management to Market Data's model
 * (architecture.md, "Between contexts"). The statement's "current price method that receives the last
 * available price" is Market Data's Current Price use case (FR-006), which takes the last close (FR-009) and
 * returns the current price for a batch of tickers.
 *
 * <p>Invariants: the ticker is never {@code GOVT} (the debt fund is the account's balance, not a holding);
 * the quantity is a whole, positive number of shares (a holding at 0 is removed from its portfolio).
 */
public final class Holding {

    private final UUID id;
    private final String ticker;
    private final long quantity;

    private Holding(UUID id, String ticker, long quantity) {
        this.id = id;
        this.ticker = ticker;
        this.quantity = quantity;
    }

    /**
     * A new holding of {@code quantity} shares of {@code ticker}.
     *
     * @throws IllegalArgumentException if the ticker is {@code GOVT} or the quantity is not positive
     */
    static Holding of(String ticker, long quantity) {
        Objects.requireNonNull(ticker, "ticker");
        if (Tickers.GOVT.equals(ticker)) {
            throw new IllegalArgumentException(Tickers.GOVT + " is the account balance, never a holding");
        }
        if (quantity <= 0) {
            throw new IllegalArgumentException("A holding's quantity must be positive: " + quantity);
        }
        return new Holding(UUID.randomUUID(), ticker, quantity);
    }

    /** The same holding (same id) with another quantity, for buys and sells (FR-003). */
    Holding withQuantity(long newQuantity) {
        if (newQuantity <= 0) {
            throw new IllegalArgumentException("A holding's quantity must be positive: " + newQuantity);
        }
        return new Holding(id, ticker, newQuantity);
    }

    public UUID id() {
        return id;
    }

    public String ticker() {
        return ticker;
    }

    /** Whole shares held, always positive. */
    public long quantity() {
        return quantity;
    }
}
