package com.challenge.fintual.entrypoints.api.portfoliomanagement.dto;

import com.challenge.fintual.portfoliomanagement.application.ports.in.OrderResult;
import com.challenge.fintual.portfoliomanagement.application.ports.in.OrderSide;
import com.challenge.fintual.portfoliomanagement.application.ports.in.OrderStatus;
import com.challenge.fintual.portfoliomanagement.application.ports.in.OrderType;
import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.util.UUID;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

/**
 * A processed order (FR-003, FR-004). Returned with 201 whatever its status: a cancelled FILL_OR_KILL or a
 * partially filled IMMEDIATE_OR_CANCEL buy is not an error (api.md).
 */
public record OrderResponse(
        @Schema(requiredMode = REQUIRED,
                description = "The order, also found in the logs", example = "3f2e1d0c-9b8a-4766-a5b4-c3d2e1f0a9b8")
        UUID orderId,
        @Schema(requiredMode = REQUIRED,
                description = "The portfolio it was placed on", example = "b5c4d3e2-f1a0-4b9c-8d7e-6f5a4b3c2d1e")
        UUID portfolioId,
        @Schema(requiredMode = REQUIRED, description = "Buy or sell", example = "BUY")
        OrderSide side,
        @Schema(description = "The buy's type; absent for a sell", example = "FILL_OR_KILL")
        @JsonInclude(JsonInclude.Include.NON_NULL)
        OrderType type,
        @Schema(requiredMode = REQUIRED, description = "The stock's ticker", example = "AAPL")
        String ticker,
        @Schema(requiredMode = REQUIRED, description = "Whole shares requested", example = "5")
        long requestedQuantity,
        @Schema(requiredMode = REQUIRED,
                description = "Whole shares actually bought or sold; 0 when cancelled", example = "5")
        long executedQuantity,
        @Schema(requiredMode = REQUIRED, description = "The current price used, 2 decimals", example = "100.00")
        BigDecimal price,
        @Schema(requiredMode = REQUIRED,
                description = "executedQuantity × price, truncated to 2 decimals", example = "500.00")
        BigDecimal amount,
        @Schema(requiredMode = REQUIRED, description = "FILLED, PARTIALLY_FILLED or CANCELLED", example = "FILLED")
        OrderStatus status) {

    public static OrderResponse from(OrderResult result) {
        return new OrderResponse(result.orderId(), result.portfolioId(), result.side(), result.type(),
                result.ticker(), result.requestedQuantity(), result.executedQuantity(), result.price(),
                result.amount(), result.status());
    }
}
