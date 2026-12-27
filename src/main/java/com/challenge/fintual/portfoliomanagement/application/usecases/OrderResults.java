package com.challenge.fintual.portfoliomanagement.application.usecases;

import com.challenge.fintual.portfoliomanagement.application.ports.in.OrderResult;
import com.challenge.fintual.portfoliomanagement.application.ports.in.OrderSide;
import com.challenge.fintual.portfoliomanagement.application.ports.in.OrderStatus;
import com.challenge.fintual.portfoliomanagement.application.ports.in.OrderType;
import com.challenge.fintual.portfoliomanagement.domain.Order;

/**
 * Maps a domain {@link Order} to the {@link OrderResult} of the inbound ports, which never expose domain
 * entities (architecture.md, "Dependencies"). Shared by the buy and sell use cases, whose results carry the
 * order's status, quantities, price and truncated amount (FR-004, FR-005).
 */
final class OrderResults {

    private OrderResults() {
    }

    static OrderResult of(Order order) {
        return new OrderResult(order.id(), order.portfolioId(),
                OrderSide.valueOf(order.side().name()),
                order.type() == null ? null : OrderType.valueOf(order.type().name()),
                order.ticker(), order.requestedQuantity(), order.executedQuantity(), order.price(), order.amount(),
                OrderStatus.valueOf(order.status().name()));
    }
}
