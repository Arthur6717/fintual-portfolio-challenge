package com.challenge.fintual.entrypoints.api.portfoliomanagement.dto;

import com.challenge.fintual.portfoliomanagement.application.ports.in.DropLevel;
import com.challenge.fintual.portfoliomanagement.application.ports.in.RebalanceAction;
import com.challenge.fintual.portfoliomanagement.application.ports.in.RebalanceView;
import com.challenge.fintual.portfoliomanagement.application.ports.in.SuggestionView;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

/** The read-only rebalance report (FR-007): what to sell and what to buy, sells first. */
public record RebalanceResponse(
        @Schema(requiredMode = REQUIRED,
                description = "The portfolio", example = "b5c4d3e2-f1a0-4b9c-8d7e-6f5a4b3c2d1e")
        UUID portfolioId,
        @Schema(requiredMode = REQUIRED,
                description = "Σ quantity × current price of the stocks held, 2 decimals; GOVT excluded",
                example = "1000.00")
        BigDecimal investedValue,
        @ArraySchema(arraySchema = @Schema(requiredMode = REQUIRED,
                description = "SELL first, then BUY, HOLD, REVIEW; ties by ticker; "
                + "empty when balanced or when nothing is held"))
        List<SuggestionResponse> suggestions) {

    public static RebalanceResponse from(RebalanceView view) {
        return new RebalanceResponse(view.portfolioId(), view.investedValue(),
                view.suggestions().stream().map(SuggestionResponse::from).toList());
    }

    /** One suggestion. */
    public record SuggestionResponse(
            @Schema(requiredMode = REQUIRED, description = "The stock's ticker", example = "AAPL")
            String ticker,
            @Schema(requiredMode = REQUIRED,
                    description = "SELL, BUY, HOLD (no automatic action) or REVIEW (manual review)", example = "SELL")
            RebalanceAction action,
            @Schema(requiredMode = REQUIRED, description = "Whole shares; 0 for HOLD and REVIEW", example = "5")
            long quantity,
            @Schema(requiredMode = REQUIRED,
                    description = "quantity × current price, truncated to 2 decimals; 0.00 for HOLD and REVIEW",
                    example = "500.00")
            BigDecimal amount,
            @Schema(requiredMode = REQUIRED,
                    description = "Drop of the current price vs. the last close, in percent; 0.00 when rising",
                    example = "10.00")
            BigDecimal dropPercent,
            @Schema(requiredMode = REQUIRED,
                    description = "NORMAL (≤ 7%), MODERATE (≤ 13%), SEVERE (≤ 20%) or EXTREME, with the default "
                    + "thresholds", example = "NORMAL")
            DropLevel level) {

        static SuggestionResponse from(SuggestionView view) {
            return new SuggestionResponse(view.ticker(), view.action(), view.quantity(), view.amount(),
                    view.dropPercent(), view.level());
        }
    }
}
