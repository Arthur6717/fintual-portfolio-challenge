package com.challenge.fintual.entrypoints.api.investors;

import com.challenge.fintual.entrypoints.api.investors.dto.InvestorListResponse;
import com.challenge.fintual.investors.application.ports.in.ListInvestorsPort;
import com.challenge.fintual.investors.application.ports.in.ListInvestorsQuery;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * {@code GET /api/v1/investors}: every investor, seeded and created alike, with its account and portfolio ids
 * (FR-013), through {@link ListInvestorsPort}. A read that never changes state. It has no input, so it cannot be
 * rejected: unknown query parameters are ignored.
 */
@RestController
@Tag(name = "Investors")
public class InvestorGetController {

    private final ListInvestorsPort listInvestors;

    public InvestorGetController(ListInvestorsPort listInvestors) {
        this.listInvestors = listInvestors;
    }

    @Operation(operationId = "listInvestors",
            summary = "List every investor with its account and portfolio ids (FR-013)",
            description = "API-created and seeded investors alike. Ordered by name, ignoring letter case and "
                    + "accents (language-neutral collation), then by id compared as text. No balances, holdings "
                    + "or prices, and no pagination or filters.")
    @ApiResponse(responseCode = "200", description = "Every investor, in the FR-013 order")
    @GetMapping(path = "/api/{version}/investors", version = "1")
    public InvestorListResponse listInvestors() {
        return InvestorListResponse.from(listInvestors.listInvestors(new ListInvestorsQuery()));
    }
}
