package com.challenge.fintual.portfoliomanagement.domain;

import com.challenge.fintual.portfoliomanagement.domain.Order.Side;
import com.challenge.fintual.portfoliomanagement.domain.Order.Status;
import com.challenge.fintual.portfoliomanagement.domain.Order.Type;
import com.challenge.fintual.portfoliomanagement.domain.exceptions.InvalidOrderException;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** FR-003, FR-004, FR-005: an order's status is derived from its requested and executed quantities. */
class OrderTest {

    private static final UUID PORTFOLIO_ID = UUID.randomUUID();
    private static final BigDecimal PRICE = new BigDecimal("100.00");

    @Test
    void shouldBeFilledWhenEveryRequestedUnitIsExecuted() {
        Order order = Order.buy(PORTFOLIO_ID, Type.FILL_OR_KILL, "AAPL", 5, 5, PRICE);

        assertThat(order.status()).isEqualTo(Status.FILLED);
        assertThat(order.side()).isEqualTo(Side.BUY);
        assertThat(order.type()).isEqualTo(Type.FILL_OR_KILL);
        assertThat(order.amount()).isEqualTo(new BigDecimal("500.00"));
        assertThat(order.id()).isNotNull();
        assertThat(order.portfolioId()).isEqualTo(PORTFOLIO_ID);
    }

    @Test
    void shouldBePartiallyFilledWhenAnImmediateOrCancelBuyExecutesSomeUnits() {
        Order order = Order.buy(PORTFOLIO_ID, Type.IMMEDIATE_OR_CANCEL, "AAPL", 5, 3, PRICE);

        assertThat(order.status()).isEqualTo(Status.PARTIALLY_FILLED);
        assertThat(order.requestedQuantity()).isEqualTo(5);
        assertThat(order.executedQuantity()).isEqualTo(3);
        assertThat(order.amount()).isEqualTo(new BigDecimal("300.00"));
    }

    @Test
    void shouldBeCancelledWithAZeroAmountWhenNothingIsExecuted() {
        Order order = Order.buy(PORTFOLIO_ID, Type.IMMEDIATE_OR_CANCEL, "AAPL", 5, 0, PRICE);

        assertThat(order.status()).isEqualTo(Status.CANCELLED);
        assertThat(order.amount()).isEqualTo(new BigDecimal("0.00"));
    }

    @Test
    void shouldRejectAPartialFillWhenTheBuyIsFillOrKill() {
        assertThatThrownBy(() -> Order.buy(PORTFOLIO_ID, Type.FILL_OR_KILL, "AAPL", 5, 3, PRICE))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void shouldRejectTheOrderWhenMoreUnitsAreExecutedThanRequestedOrFewerThanZero() {
        assertThatThrownBy(() -> Order.buy(PORTFOLIO_ID, Type.IMMEDIATE_OR_CANCEL, "AAPL", 5, 6, PRICE))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> Order.buy(PORTFOLIO_ID, Type.IMMEDIATE_OR_CANCEL, "AAPL", 5, -1, PRICE))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void shouldRejectTheOrderWhenTheRequestedQuantityIsNotPositive() {
        assertThatThrownBy(() -> Order.buy(PORTFOLIO_ID, Type.FILL_OR_KILL, "AAPL", 0, 0, PRICE))
                .isInstanceOf(InvalidOrderException.class);
        assertThatThrownBy(() -> Order.sell(PORTFOLIO_ID, "AAPL", -1, PRICE))
                .isInstanceOf(InvalidOrderException.class);
        assertThatThrownBy(() -> Order.requirePositiveQuantity(0)).isInstanceOf(InvalidOrderException.class);
    }

    @Test
    void shouldBeAFilledSellWithoutTypeWhenSelling() {
        Order order = Order.sell(PORTFOLIO_ID, "AAPL", 2, new BigDecimal("120.00"));

        assertThat(order.side()).isEqualTo(Side.SELL);
        assertThat(order.type()).isNull();
        assertThat(order.status()).isEqualTo(Status.FILLED);
        assertThat(order.executedQuantity()).isEqualTo(2);
        assertThat(order.amount()).isEqualTo(new BigDecimal("240.00"));
    }

    @Test
    void shouldTruncateTheCostWhenItHasMoreThanTwoDecimals() {
        assertThat(Order.costOf(3, new BigDecimal("33.339"))).isEqualTo(new BigDecimal("100.01"));
        assertThat(Order.costOf(3, new BigDecimal("100.00"))).isEqualTo(new BigDecimal("300.00"));
    }

    @Test
    void shouldFillAllOrNothingWhenTheBuyIsFillOrKill() {
        assertThat(Order.fillableQuantity(Type.FILL_OR_KILL, 5, 100)).isEqualTo(5);
        assertThat(Order.fillableQuantity(Type.FILL_OR_KILL, 5, 5)).isEqualTo(5);
        assertThat(Order.fillableQuantity(Type.FILL_OR_KILL, 5, 4)).isZero();
    }

    @Test
    void shouldFillUpToTheAvailableUnitsWhenTheBuyIsImmediateOrCancel() {
        assertThat(Order.fillableQuantity(Type.IMMEDIATE_OR_CANCEL, 5, 100)).isEqualTo(5);
        assertThat(Order.fillableQuantity(Type.IMMEDIATE_OR_CANCEL, 5, 3)).isEqualTo(3);
        assertThat(Order.fillableQuantity(Type.IMMEDIATE_OR_CANCEL, 5, 0)).isZero();
    }
}
