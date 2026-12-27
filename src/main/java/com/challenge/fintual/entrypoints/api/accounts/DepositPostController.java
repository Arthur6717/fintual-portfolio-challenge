package com.challenge.fintual.entrypoints.api.accounts;

import com.challenge.fintual.accounts.application.ports.in.DepositCommand;
import com.challenge.fintual.accounts.application.ports.in.DepositPort;
import com.challenge.fintual.entrypoints.api.RequestChecks;
import com.challenge.fintual.entrypoints.api.accounts.dto.DepositRequest;
import com.challenge.fintual.entrypoints.api.accounts.dto.DepositResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * {@code POST /api/v1/accounts/{accountId}/deposits}: deposits money into the account's {@code GOVT} balance
 * (FR-012). Checks the amount by hand (api.md): 0, negative or more than two decimals is a 400 and is never
 * truncated. Idempotency is out of scope: a retried request records a second deposit.
 */
@RestController
@Tag(name = "Accounts")
public class DepositPostController {

    private final DepositPort deposit;

    public DepositPostController(DepositPort deposit) {
        this.deposit = deposit;
    }

    @Operation(operationId = "deposit", summary = "Deposit money into the account's GOVT balance (FR-012)",
            description = "Not idempotent: sending the same request twice records two deposits.")
    @ApiResponse(responseCode = "201", description = "Deposit recorded")
    @ApiResponse(responseCode = "400",
            description = "Amount missing, 0 or less, or with more than 2 decimals; malformed account id",
            content = @Content(mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                    schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "404", description = "Unknown account",
            content = @Content(mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                    schema = @Schema(implementation = ProblemDetail.class)))
    @PostMapping(path = "/api/{version}/accounts/{accountId}/deposits", version = "1")
    @ResponseStatus(HttpStatus.CREATED)
    public DepositResponse deposit(@PathVariable UUID accountId, @RequestBody DepositRequest request) {
        BigDecimal amount = RequestChecks.requirePositiveAmount(request.amount(), "amount");
        return DepositResponse.from(deposit.deposit(new DepositCommand(accountId, amount)));
    }
}
