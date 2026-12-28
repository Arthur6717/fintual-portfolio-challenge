package com.challenge.fintual.entrypoints.api.portfoliomanagement.dto;

import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.util.List;

/**
 * Body of {@code PUT /api/v1/portfolios/{portfolioId}/allocation} (FR-011): the whole new allocation. The
 * controller checks that each entry has a ticker and a weight (400); the business rules (weights &gt; 0 with at
 * most 2 decimals, adding up to 100.00, no {@code GOVT}, no ticker twice, known tickers) are the domain's (422).
 *
 * @param weights required; each ticker once
 */
public record SetAllocationRequest(
        @ArraySchema(arraySchema = @Schema(description = "Each ticker once, weight > 0 with at most 2 decimals, "
                + "adding up to 100.00; GOVT never allowed", requiredMode = Schema.RequiredMode.REQUIRED))
        List<WeightRequest> weights) {

    /** One target weight. */
    public record WeightRequest(
            @Schema(description = "The stock's ticker (NASDAQ-100)", example = "META",
                    requiredMode = Schema.RequiredMode.REQUIRED)
            String ticker,
            @Schema(description = "Target weight in percent, > 0, at most 2 decimals", example = "40.00",
                    requiredMode = Schema.RequiredMode.REQUIRED)
            BigDecimal weight) {
    }
}
