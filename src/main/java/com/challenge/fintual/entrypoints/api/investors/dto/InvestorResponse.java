package com.challenge.fintual.entrypoints.api.investors.dto;

import com.challenge.fintual.investors.application.ports.in.CreatedInvestor;
import io.swagger.v3.oas.annotations.media.Schema;

import java.util.UUID;

/** The ids created with an investor (FR-001, FR-002, FR-003). */
public record InvestorResponse(
        @Schema(description = "The new investor", example = "3f2b1c9e-8a4d-4e5f-9b6a-1c2d3e4f5a6b")
        UUID investorId,
        @Schema(description = "Its single account, holding the GOVT balance", example = "7a1e2d3c-4b5a-6978-8c9d-0e1f2a3b4c5d")
        UUID accountId,
        @Schema(description = "That account's single portfolio", example = "b5c4d3e2-f1a0-4b9c-8d7e-6f5a4b3c2d1e")
        UUID portfolioId) {

    public static InvestorResponse from(CreatedInvestor created) {
        return new InvestorResponse(created.investorId(), created.accountId(), created.portfolioId());
    }
}
