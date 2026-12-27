package com.challenge.fintual.entrypoints.api.accounts.dto;

import com.challenge.fintual.accounts.application.ports.in.DepositResult;
import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/** A recorded deposit and the balance right after it (FR-012). */
public record DepositResponse(
        @Schema(description = "The deposit record", example = "9c8b7a6f-5e4d-4c3b-a291-0f1e2d3c4b5a")
        UUID depositId,
        @Schema(description = "The account that received it", example = "7a1e2d3c-4b5a-6978-8c9d-0e1f2a3b4c5d")
        UUID accountId,
        @Schema(description = "The amount deposited, 2 decimals", example = "250.50")
        BigDecimal amount,
        @Schema(description = "The account's GOVT balance after the deposit, 2 decimals", example = "1250.50")
        BigDecimal balance,
        @Schema(description = "When it was received (UTC)", example = "2026-12-27T10:15:30Z")
        Instant timestamp) {

    public static DepositResponse from(DepositResult result) {
        return new DepositResponse(result.depositId(), result.accountId(), result.amount(), result.balance(),
                result.timestamp());
    }
}
