package com.challenge.fintual.entrypoints.api.portfoliomanagement.dto;

import com.challenge.fintual.portfoliomanagement.application.ports.in.HoldingView;
import com.challenge.fintual.portfoliomanagement.application.ports.in.PortfolioView;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

/** A portfolio's holdings and its account's {@code GOVT} balance (FR-003). */
public record PortfolioResponse(
        @Schema(requiredMode = REQUIRED,
                description = "The portfolio", example = "b5c4d3e2-f1a0-4b9c-8d7e-6f5a4b3c2d1e")
        UUID portfolioId,
        @Schema(requiredMode = REQUIRED, description = "Its account", example = "7a1e2d3c-4b5a-6978-8c9d-0e1f2a3b4c5d")
        UUID accountId,
        @ArraySchema(arraySchema = @Schema(requiredMode = REQUIRED,
                description = "Stocks held, sorted by ticker; GOVT never appears here"))
        List<HoldingResponse> holdings,
        @Schema(requiredMode = REQUIRED,
                description = "The account's balance, all held in GOVT, 2 decimals", example = "1000.00")
        BigDecimal govtBalance) {

    public static PortfolioResponse from(PortfolioView view) {
        return new PortfolioResponse(view.portfolioId(), view.accountId(),
                view.holdings().stream().map(HoldingResponse::from).toList(), view.govtBalance());
    }

    /** One holding: a stock and how many whole shares of it are held. */
    public record HoldingResponse(
            @Schema(requiredMode = REQUIRED, description = "The stock's ticker", example = "AAPL")
            String ticker,
            @Schema(requiredMode = REQUIRED, description = "Whole shares held", example = "5", minimum = "1")
            long quantity) {

        static HoldingResponse from(HoldingView holding) {
            return new HoldingResponse(holding.ticker(), holding.quantity());
        }
    }
}
