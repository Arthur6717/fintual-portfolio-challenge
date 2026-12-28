package com.challenge.fintual.entrypoints.api.investors.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;

/**
 * Body of {@code POST /api/v1/investors} (FR-001). Fields are checked by hand in the controller (api.md).
 *
 * @param name           required, not blank
 * @param initialBalance required, 0 or more, at most two decimals; never truncated
 */
public record CreateInvestorRequest(
        @Schema(description = "The investor's name", example = "Ana", requiredMode = Schema.RequiredMode.REQUIRED)
        String name,
        @Schema(description = "Initial GOVT balance: 0 or more, at most 2 decimals (more are rejected, never truncated)",
                example = "1000.00", minimum = "0", requiredMode = Schema.RequiredMode.REQUIRED)
        BigDecimal initialBalance) {
}
