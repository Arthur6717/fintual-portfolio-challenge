package com.challenge.fintual.entrypoints.api.investors;

import com.challenge.fintual.entrypoints.api.RequestChecks;
import com.challenge.fintual.entrypoints.api.investors.dto.CreateInvestorRequest;
import com.challenge.fintual.entrypoints.api.investors.dto.InvestorResponse;
import com.challenge.fintual.investors.application.ports.in.CreateInvestorCommand;
import com.challenge.fintual.investors.application.ports.in.CreateInvestorPort;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;

/**
 * {@code POST /api/v1/investors}: creates an investor with its account and empty portfolio (FR-001, FR-002,
 * FR-003). Checks the input by hand (api.md), then calls {@link CreateInvestorPort}.
 */
@RestController
@Tag(name = "Investors")
public class InvestorPostController {

    private final CreateInvestorPort createInvestor;

    public InvestorPostController(CreateInvestorPort createInvestor) {
        this.createInvestor = createInvestor;
    }

    @Operation(operationId = "createInvestor",
            summary = "Create an investor with its account and portfolio (FR-001, FR-002, FR-003)",
            description = "The initial balance is held in GOVT. The portfolio starts with no holdings.")
    @ApiResponse(responseCode = "201", description = "Investor, account and portfolio created")
    @ApiResponse(responseCode = "400",
            description = "Missing or blank name, or an initial balance that is missing, negative or has more than 2 decimals",
            content = @Content(mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                    schema = @Schema(implementation = ProblemDetail.class)))
    @PostMapping(path = "/api/{version}/investors", version = "1")
    @ResponseStatus(HttpStatus.CREATED)
    public InvestorResponse createInvestor(@RequestBody CreateInvestorRequest request) {
        String name = RequestChecks.requireText(request.name(), "name");
        BigDecimal initialBalance = RequestChecks.requireNonNegativeAmount(request.initialBalance(), "initialBalance");
        return InvestorResponse.from(createInvestor.createInvestor(new CreateInvestorCommand(name, initialBalance)));
    }
}
