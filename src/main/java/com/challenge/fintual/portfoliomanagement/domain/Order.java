package com.challenge.fintual.portfoliomanagement.domain;

import com.challenge.fintual.portfoliomanagement.domain.exceptions.InvalidOrderException;
import com.challenge.fintual.shared.domain.Amounts;

import java.math.BigDecimal;
import java.util.Objects;
import java.util.UUID;

/**
 * A processed buy or sell order of whole shares of one stock (FR-003, FR-004, FR-005). It is not persisted: it
 * is built once its outcome is known, under the investor's account lock, and returned and logged (research R7,
 * R12).
 *
 * <p>Its status is derived from the requested and executed quantities (data-model.md, Order, "State"):
 * <ul>
 *   <li>{@link Status#CANCELLED}: nothing executed (no units available; nothing changes);</li>
 *   <li>{@link Status#FILLED}: every requested unit executed;</li>
 *   <li>{@link Status#PARTIALLY_FILLED}: some executed, only for {@link Type#IMMEDIATE_OR_CANCEL} buys.</li>
 * </ul>
 * A sell always executes its full quantity (sells are not limited by market availability), or is rejected
 * before an order exists.
 *
 * <p>Its {@code amount} is {@code executed × price}, truncated to two decimals (FR-005).
 */
public final class Order {

    /** Buy with the {@code GOVT} balance, or sell back into it. */
    public enum Side { BUY, SELL }

    /** How a buy handles a shortage of units (FR-004). Sells have no type. */
    public enum Type {
        /** Every requested unit, or none: the order is cancelled when fewer are available. */
        FILL_OR_KILL,
        /** As many of the requested units as are available, possibly none. */
        IMMEDIATE_OR_CANCEL
    }

    /** The outcome of a processed order. */
    public enum Status { FILLED, PARTIALLY_FILLED, CANCELLED }

    private final UUID id;
    private final UUID portfolioId;
    private final Side side;
    private final Type type;
    private final String ticker;
    private final long requestedQuantity;
    private final long executedQuantity;
    private final BigDecimal price;
    private final BigDecimal amount;
    private final Status status;

    private Order(UUID portfolioId, Side side, Type type, String ticker, long requested, long executed,
                  BigDecimal price) {
        this.id = UUID.randomUUID();
        this.portfolioId = Objects.requireNonNull(portfolioId, "portfolioId");
        this.side = side;
        this.type = type;
        this.ticker = Objects.requireNonNull(ticker, "ticker");
        this.requestedQuantity = requirePositiveQuantity(requested);
        if (executed < 0 || executed > requested) {
            throw new IllegalArgumentException(
                    "Executed quantity " + executed + " must be between 0 and the requested " + requested);
        }
        this.executedQuantity = executed;
        this.price = Objects.requireNonNull(price, "price");
        this.amount = costOf(executed, price);
        this.status = executed == 0 ? Status.CANCELLED
                : executed == requested ? Status.FILLED
                : Status.PARTIALLY_FILLED;
        if (status == Status.PARTIALLY_FILLED && type != Type.IMMEDIATE_OR_CANCEL) {
            throw new IllegalArgumentException("Only an IMMEDIATE_OR_CANCEL buy can be partially filled");
        }
    }

    /**
     * A processed buy.
     *
     * @param executed the units actually reserved and paid for; 0 when cancelled
     * @param price    the current price it was executed at (FR-006)
     * @throws InvalidOrderException    if the requested quantity is not positive
     * @throws IllegalArgumentException if {@code executed} is out of range, or partial for a FILL_OR_KILL buy
     */
    public static Order buy(UUID portfolioId, Type type, String ticker, long requested, long executed,
                            BigDecimal price) {
        return new Order(portfolioId, Side.BUY, Objects.requireNonNull(type, "type"), ticker, requested, executed,
                price);
    }

    /**
     * A sell of the whole requested quantity, always {@link Status#FILLED} (FR-003).
     *
     * @throws InvalidOrderException if the quantity is not positive
     */
    public static Order sell(UUID portfolioId, String ticker, long quantity, BigDecimal price) {
        return new Order(portfolioId, Side.SELL, null, ticker, quantity, quantity, price);
    }

    /**
     * Checks an order quantity: shares are whole, positive units (FR-005).
     *
     * @return the quantity
     * @throws InvalidOrderException if it is 0 or negative
     */
    public static long requirePositiveQuantity(long quantity) {
        if (quantity <= 0) {
            throw new InvalidOrderException("An order quantity must be a positive whole number: " + quantity);
        }
        return quantity;
    }

    /**
     * The quantity a buy can fill with the units available now (FR-004; research R7, "Buy sequence", step 2):
     * the requested quantity for FILL_OR_KILL when enough units are available, otherwise 0; and
     * {@code min(requested, available)} for IMMEDIATE_OR_CANCEL.
     */
    public static long fillableQuantity(Type type, long requested, long available) {
        return switch (type) {
            case FILL_OR_KILL -> available >= requested ? requested : 0;
            case IMMEDIATE_OR_CANCEL -> Math.max(0, Math.min(requested, available));
        };
    }

    /** {@code quantity × price}, truncated to two decimals (FR-005): the cost of a buy, the proceeds of a sell. */
    public static BigDecimal costOf(long quantity, BigDecimal price) {
        return Amounts.truncate(price.multiply(BigDecimal.valueOf(quantity)));
    }

    public UUID id() {
        return id;
    }

    public UUID portfolioId() {
        return portfolioId;
    }

    public Side side() {
        return side;
    }

    /** The buy's type; {@code null} for a sell. */
    public Type type() {
        return type;
    }

    public String ticker() {
        return ticker;
    }

    public long requestedQuantity() {
        return requestedQuantity;
    }

    public long executedQuantity() {
        return executedQuantity;
    }

    /** The current price used, with two decimals. */
    public BigDecimal price() {
        return price;
    }

    /** {@code executed × price}, truncated to two decimals; 0.00 when cancelled. */
    public BigDecimal amount() {
        return amount;
    }

    public Status status() {
        return status;
    }
}
