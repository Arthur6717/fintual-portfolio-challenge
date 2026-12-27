package com.challenge.fintual.entrypoints.api.portfoliomanagement;

import com.challenge.fintual.entrypoints.api.portfoliomanagement.dto.PortfolioResponse;
import com.challenge.fintual.portfoliomanagement.application.ports.in.GetPortfolioPort;
import com.challenge.fintual.portfoliomanagement.application.ports.in.GetPortfolioQuery;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

/**
 * {@code GET /api/v1/portfolios/{portfolioId}}: the portfolio's holdings and {@code GOVT} balance (FR-003).
 * A read that never changes state.
 */
@RestController
@Tag(name = "Portfolios")
public class PortfolioGetController {

    private final GetPortfolioPort getPortfolio;

    public PortfolioGetController(GetPortfolioPort getPortfolio) {
        this.getPortfolio = getPortfolio;
    }

    @Operation(operationId = "getPortfolio", summary = "View holdings and GOVT balance (FR-003)")
    @ApiResponse(responseCode = "200", description = "Portfolio")
    @ApiResponse(responseCode = "400", description = "Malformed portfolio id",
            content = @Content(mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                    schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "404", description = "Unknown portfolio",
            content = @Content(mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                    schema = @Schema(implementation = ProblemDetail.class)))
    @GetMapping(path = "/api/{version}/portfolios/{portfolioId}", version = "1")
    public PortfolioResponse getPortfolio(@PathVariable UUID portfolioId) {
        return PortfolioResponse.from(getPortfolio.getPortfolio(new GetPortfolioQuery(portfolioId)));
    }
}
