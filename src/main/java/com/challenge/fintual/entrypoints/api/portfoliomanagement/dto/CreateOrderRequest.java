package com.challenge.fintual.entrypoints.api.portfoliomanagement.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;

/**
 * Body of {@code POST /api/v1/portfolios/{portfolioId}/orders} (FR-003, FR-004). Every field is checked by hand
 * in the controller (api.md), so enum values arrive as text and the quantity as a number that may be
 * fractional, to be rejected with 400 instead of being cut by the JSON reader.
 *
 * @param side     required: {@code BUY} or {@code SELL}
 * @param type     required for {@code BUY} ({@code FILL_OR_KILL} or {@code IMMEDIATE_OR_CANCEL}); absent for
 *                 {@code SELL}
 * @param ticker   required: a catalog stock, never {@code GOVT}
 * @param quantity required: a positive whole number of shares
 */
public record CreateOrderRequest(
        @Schema(description = "Buy with the GOVT balance or sell into it", example = "BUY",
                allowableValues = {"BUY", "SELL"}, requiredMode = Schema.RequiredMode.REQUIRED)
        String side,
        @Schema(description = "Required for BUY; must be absent for SELL", example = "FILL_OR_KILL",
                allowableValues = {"FILL_OR_KILL", "IMMEDIATE_OR_CANCEL"})
        String type,
        @Schema(description = "The stock's ticker (NASDAQ-100); GOVT is not a stock", example = "AAPL",
                requiredMode = Schema.RequiredMode.REQUIRED)
        String ticker,
        @Schema(description = "Whole shares, 1 or more; fractions are rejected", example = "5", type = "integer",
                format = "int64", minimum = "1", requiredMode = Schema.RequiredMode.REQUIRED)
        BigDecimal quantity) {
}
