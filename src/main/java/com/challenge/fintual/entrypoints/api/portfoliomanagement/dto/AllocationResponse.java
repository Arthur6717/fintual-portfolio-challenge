package com.challenge.fintual.entrypoints.api.portfoliomanagement.dto;

import com.challenge.fintual.portfoliomanagement.application.ports.in.AllocationView;
import com.challenge.fintual.portfoliomanagement.application.ports.in.WeightEntry;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

/** The target allocation now in force (FR-011). */
public record AllocationResponse(
        @Schema(requiredMode = REQUIRED,
                description = "The portfolio", example = "b5c4d3e2-f1a0-4b9c-8d7e-6f5a4b3c2d1e")
        UUID portfolioId,
        @ArraySchema(arraySchema = @Schema(requiredMode = REQUIRED, description = "The weights, in the order given"))
        List<WeightResponse> weights) {

    public static AllocationResponse from(AllocationView view) {
        return new AllocationResponse(view.portfolioId(), view.weights().stream().map(WeightResponse::from).toList());
    }

    /** One stored weight. */
    public record WeightResponse(
            @Schema(requiredMode = REQUIRED, description = "The stock's ticker", example = "META")
            String ticker,
            @Schema(requiredMode = REQUIRED, description = "Target weight in percent, 2 decimals", example = "40.00")
            BigDecimal weight) {

        static WeightResponse from(WeightEntry entry) {
            return new WeightResponse(entry.ticker(), entry.weight());
        }
    }
}
