package com.challenge.fintual.entrypoints.api.accounts.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;

/**
 * Body of {@code POST /api/v1/accounts/{accountId}/deposits} (FR-012). Checked by hand in the controller.
 *
 * @param amount required, greater than 0, at most two decimals; never truncated
 */
public record DepositRequest(
        @Schema(description = "Amount to deposit: greater than 0, at most 2 decimals (more are rejected, never truncated)",
                example = "250.50", exclusiveMinimumValue = 0, requiredMode = Schema.RequiredMode.REQUIRED)
        BigDecimal amount) {
}
