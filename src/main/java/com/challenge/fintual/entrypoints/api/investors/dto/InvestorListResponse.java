package com.challenge.fintual.entrypoints.api.investors.dto;

import com.challenge.fintual.investors.application.ports.in.InvestorList;
import com.challenge.fintual.investors.application.ports.in.InvestorSummary;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;
import java.util.UUID;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

/**
 * Every investor with its account and portfolio ids (FR-013). The list is wrapped in an object, so pagination or
 * a total can be added later as new fields without a new API version (spec 002 research R1).
 */
public record InvestorListResponse(
        @ArraySchema(arraySchema = @Schema(requiredMode = REQUIRED,
                description = "Every investor, in the FR-013 order; empty when there are none"))
        List<InvestorSummaryResponse> investors) {

    /** Keeps the order of the port. */
    public static InvestorListResponse from(InvestorList list) {
        return new InvestorListResponse(list.investors().stream().map(InvestorSummaryResponse::from).toList());
    }

    /** One listed investor: its name and ids. No balance, holdings or prices. */
    public record InvestorSummaryResponse(
            @Schema(requiredMode = REQUIRED,
                    description = "The investor", example = "3f2b1c9e-8a4d-4e5f-9b6a-1c2d3e4f5a6b")
            UUID investorId,
            @Schema(requiredMode = REQUIRED, description = "Its name", example = "Ana", minLength = 1)
            String name,
            @Schema(requiredMode = REQUIRED,
                    description = "Its single account", example = "7a1e2d3c-4b5a-6978-8c9d-0e1f2a3b4c5d")
            UUID accountId,
            @Schema(requiredMode = REQUIRED,
                    description = "That account's single portfolio", example = "b5c4d3e2-f1a0-4b9c-8d7e-6f5a4b3c2d1e")
            UUID portfolioId) {

        static InvestorSummaryResponse from(InvestorSummary summary) {
            return new InvestorSummaryResponse(summary.investorId(), summary.name(), summary.accountId(),
                    summary.portfolioId());
        }
    }
}
