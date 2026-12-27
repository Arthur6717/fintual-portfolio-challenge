package com.challenge.fintual.entrypoints.api.portfoliomanagement;

import com.challenge.fintual.entrypoints.api.RequestChecks;
import com.challenge.fintual.entrypoints.api.portfoliomanagement.dto.CreateOrderRequest;
import com.challenge.fintual.entrypoints.api.portfoliomanagement.dto.OrderResponse;
import com.challenge.fintual.portfoliomanagement.application.ports.in.BuyStocksCommand;
import com.challenge.fintual.portfoliomanagement.application.ports.in.BuyStocksPort;
import com.challenge.fintual.portfoliomanagement.application.ports.in.OrderResult;
import com.challenge.fintual.portfoliomanagement.application.ports.in.OrderSide;
import com.challenge.fintual.portfoliomanagement.application.ports.in.OrderType;
import com.challenge.fintual.portfoliomanagement.application.ports.in.SellStocksCommand;
import com.challenge.fintual.portfoliomanagement.application.ports.in.SellStocksPort;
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

import java.util.UUID;

/**
 * {@code POST /api/v1/portfolios/{portfolioId}/orders}: buys or sells whole shares (FR-003, FR-004, FR-010).
 *
 * <p>Checks the request by hand (api.md): a known {@code side}; a {@code type} required for BUY and absent for
 * SELL; a ticker; a positive whole quantity. Then it dispatches by side to {@link BuyStocksPort} or
 * {@link SellStocksPort}. Every processed order is a 201, whatever its status; business rejections (funds,
 * holdings, unknown ticker or {@code GOVT}) are 422.
 */
@RestController
@Tag(name = "Portfolios")
public class OrderPostController {

    private final BuyStocksPort buyStocks;
    private final SellStocksPort sellStocks;

    public OrderPostController(BuyStocksPort buyStocks, SellStocksPort sellStocks) {
        this.buyStocks = buyStocks;
        this.sellStocks = sellStocks;
    }

    @Operation(operationId = "placeOrder", summary = "Buy or sell stocks (FR-003, FR-004, FR-010)",
            description = "A cancelled FILL_OR_KILL or a partially filled IMMEDIATE_OR_CANCEL is not an error "
                    + "(201 with its status). Insufficient funds, selling more than held, an unknown ticker or "
                    + "GOVT are business rejections (422).")
    @ApiResponse(responseCode = "201", description = "Order processed")
    @ApiResponse(responseCode = "400",
            description = "Unknown side or type, type missing for BUY or sent for SELL, missing ticker, quantity "
                    + "not a positive whole number; malformed portfolio id",
            content = @Content(mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                    schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "404", description = "Unknown portfolio",
            content = @Content(mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                    schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "422",
            description = "Insufficient funds, selling more than held, unknown ticker or GOVT",
            content = @Content(mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                    schema = @Schema(implementation = ProblemDetail.class)))
    @PostMapping(path = "/api/{version}/portfolios/{portfolioId}/orders", version = "1")
    @ResponseStatus(HttpStatus.CREATED)
    public OrderResponse placeOrder(@PathVariable UUID portfolioId, @RequestBody CreateOrderRequest request) {
        OrderSide side = RequestChecks.requireKnownValue(request.side(), OrderSide.class, "side");
        String ticker = RequestChecks.requireText(request.ticker(), "ticker");
        long quantity = RequestChecks.requirePositiveWholeQuantity(request.quantity(), "quantity");
        OrderResult result = switch (side) {
            case BUY -> {
                OrderType type = RequestChecks.requireKnownValue(request.type(), OrderType.class, "type");
                yield buyStocks.buyStocks(new BuyStocksCommand(portfolioId, ticker, quantity, type));
            }
            case SELL -> {
                RequestChecks.requireAbsent(request.type(), "type", "side is SELL");
                yield sellStocks.sellStocks(new SellStocksCommand(portfolioId, ticker, quantity));
            }
        };
        return OrderResponse.from(result);
    }
}
