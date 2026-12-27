package com.challenge.fintual.portfoliomanagement.application.ports.in;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * A processed order (FR-003, FR-004).
 *
 * @param orderId           the order's id, also found in the logs (NFR-007)
 * @param portfolioId       the portfolio it was placed on
 * @param side              buy or sell
 * @param type              the buy's type; {@code null} for a sell
 * @param ticker            the stock
 * @param requestedQuantity whole shares requested
 * @param executedQuantity  whole shares actually bought or sold; 0 when cancelled
 * @param price             the current price used (FR-006), two decimals
 * @param amount            {@code executedQuantity × price}, truncated to two decimals (FR-005)
 * @param status            filled, partially filled or cancelled
 */
public record OrderResult(UUID orderId, UUID portfolioId, OrderSide side, OrderType type, String ticker,
                          long requestedQuantity, long executedQuantity, BigDecimal price, BigDecimal amount,
                          OrderStatus status) {
}
