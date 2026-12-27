package com.challenge.fintual.entrypoints.api.portfoliomanagement;

import com.challenge.fintual.entrypoints.api.RequestChecks;
import com.challenge.fintual.entrypoints.api.portfoliomanagement.dto.AllocationResponse;
import com.challenge.fintual.entrypoints.api.portfoliomanagement.dto.SetAllocationRequest;
import com.challenge.fintual.entrypoints.api.portfoliomanagement.dto.SetAllocationRequest.WeightRequest;
import com.challenge.fintual.portfoliomanagement.application.ports.in.SetAllocationCommand;
import com.challenge.fintual.portfoliomanagement.application.ports.in.SetAllocationPort;
import com.challenge.fintual.portfoliomanagement.application.ports.in.WeightEntry;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * {@code PUT /api/v1/portfolios/{portfolioId}/allocation}: sets or replaces, as a whole, the portfolio's target
 * allocation (FR-011).
 *
 * <p>Checks the request's shape by hand (api.md): a {@code weights} list whose entries each have a ticker and a
 * weight (400). The weights are passed as received, never truncated; the business rules (weights &gt; 0 with at
 * most 2 decimals, adding up to 100.00, no {@code GOVT}, no ticker twice, tickers in the catalog) are checked
 * in Portfolio Management and rejected with 422 (research R9).
 */
@RestController
@Tag(name = "Portfolios")
public class AllocationPutController {

    private final SetAllocationPort setAllocation;

    public AllocationPutController(SetAllocationPort setAllocation) {
        this.setAllocation = setAllocation;
    }

    @Operation(operationId = "setAllocation", summary = "Set or replace the whole target allocation (FR-011)",
            description = "Holdings and the GOVT balance never change. A rejected allocation leaves the "
                    + "previous one in force.")
    @ApiResponse(responseCode = "200", description = "Allocation stored")
    @ApiResponse(responseCode = "400",
            description = "Missing or malformed body, an entry without ticker or weight; malformed portfolio id",
            content = @Content(mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                    schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "404", description = "Unknown portfolio",
            content = @Content(mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                    schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "422",
            description = "Empty, a weight ≤ 0 or with more than 2 decimals, not adding up to 100.00, GOVT, a "
                    + "ticker twice, or a ticker outside the catalog",
            content = @Content(mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                    schema = @Schema(implementation = ProblemDetail.class)))
    @PutMapping(path = "/api/{version}/portfolios/{portfolioId}/allocation", version = "1")
    public AllocationResponse setAllocation(@PathVariable UUID portfolioId,
                                            @RequestBody SetAllocationRequest request) {
        List<WeightRequest> weights = RequestChecks.requirePresent(request.weights(), "weights");
        List<WeightEntry> entries = new ArrayList<>();
        for (int i = 0; i < weights.size(); i++) {
            String field = "weights[" + i + "]";
            WeightRequest weight = RequestChecks.requirePresent(weights.get(i), field);
            entries.add(new WeightEntry(RequestChecks.requireText(weight.ticker(), field + ".ticker"),
                    RequestChecks.requirePresent(weight.weight(), field + ".weight")));
        }
        return AllocationResponse.from(setAllocation.setAllocation(new SetAllocationCommand(portfolioId, entries)));
    }
}
