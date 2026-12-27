package com.challenge.fintual.entrypoints.api.portfoliomanagement;

import com.challenge.fintual.entrypoints.api.portfoliomanagement.dto.RebalanceResponse;
import com.challenge.fintual.portfoliomanagement.application.ports.in.GetRebalancePort;
import com.challenge.fintual.portfoliomanagement.application.ports.in.GetRebalanceQuery;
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
 * {@code GET /api/v1/portfolios/{portfolioId}/rebalance}: the read-only rebalance report (FR-007). A
 * {@code GET} that never changes state; no endpoint applies the report (api.md).
 */
@RestController
@Tag(name = "Portfolios")
public class RebalanceGetController {

    private final GetRebalancePort getRebalance;

    public RebalanceGetController(GetRebalancePort getRebalance) {
        this.getRebalance = getRebalance;
    }

    @Operation(operationId = "getRebalance", summary = "Read-only rebalance report (FR-007); never buys or sells")
    @ApiResponse(responseCode = "200", description = "Report (empty suggestions when balanced or empty)")
    @ApiResponse(responseCode = "400", description = "Malformed portfolio id",
            content = @Content(mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                    schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "404", description = "Unknown portfolio",
            content = @Content(mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                    schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "422", description = "The portfolio has no target allocation",
            content = @Content(mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                    schema = @Schema(implementation = ProblemDetail.class)))
    @GetMapping(path = "/api/{version}/portfolios/{portfolioId}/rebalance", version = "1")
    public RebalanceResponse getRebalance(@PathVariable UUID portfolioId) {
        return RebalanceResponse.from(getRebalance.getRebalance(new GetRebalanceQuery(portfolioId)));
    }
}
