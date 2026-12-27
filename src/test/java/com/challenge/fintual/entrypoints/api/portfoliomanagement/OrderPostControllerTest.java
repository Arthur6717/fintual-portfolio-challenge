package com.challenge.fintual.entrypoints.api.portfoliomanagement;

import com.challenge.fintual.portfoliomanagement.application.ports.in.BuyStocksCommand;
import com.challenge.fintual.portfoliomanagement.application.ports.in.BuyStocksPort;
import com.challenge.fintual.portfoliomanagement.application.ports.in.OrderResult;
import com.challenge.fintual.portfoliomanagement.application.ports.in.OrderSide;
import com.challenge.fintual.portfoliomanagement.application.ports.in.OrderStatus;
import com.challenge.fintual.portfoliomanagement.application.ports.in.OrderType;
import com.challenge.fintual.portfoliomanagement.application.ports.in.SellStocksCommand;
import com.challenge.fintual.portfoliomanagement.application.ports.in.SellStocksPort;
import com.challenge.fintual.portfoliomanagement.domain.exceptions.InsufficientFundsException;
import com.challenge.fintual.portfoliomanagement.domain.exceptions.InsufficientHoldingsException;
import com.challenge.fintual.portfoliomanagement.domain.exceptions.PortfolioNotFoundException;
import com.challenge.fintual.portfoliomanagement.domain.exceptions.UnknownStockException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.math.BigDecimal;
import java.util.Set;
import java.util.UUID;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * {@code POST /api/v1/portfolios/{id}/orders} (FR-003, FR-004): 201 for every processed order, whatever its
 * status; 400 for invalid input; 404 for an unknown portfolio; 422 for business rejections.
 */
@WebMvcTest(controllers = OrderPostController.class)
class OrderPostControllerTest {

    private static final UUID PORTFOLIO_ID = UUID.randomUUID();
    private static final String ORDERS = "/api/v1/portfolios/{id}/orders";

    // Field injection is the standard way to receive MockMvc in a Spring test; production code uses constructors.
    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private BuyStocksPort buyStocks;
    @MockitoBean
    private SellStocksPort sellStocks;

    @Test
    void shouldReturn201WithAFilledOrderWhenAFillOrKillBuyIsFilled() throws Exception {
        when(buyStocks.buyStocks(new BuyStocksCommand(PORTFOLIO_ID, "AAPL", 5, OrderType.FILL_OR_KILL)))
                .thenReturn(buyResult(OrderType.FILL_OR_KILL, 5, 5, "500.00", OrderStatus.FILLED));

        place("""
                {"side": "BUY", "type": "FILL_OR_KILL", "ticker": "AAPL", "quantity": 5}""")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.orderId").isNotEmpty())
                .andExpect(jsonPath("$.portfolioId").value(PORTFOLIO_ID.toString()))
                .andExpect(jsonPath("$.side").value("BUY"))
                .andExpect(jsonPath("$.type").value("FILL_OR_KILL"))
                .andExpect(jsonPath("$.ticker").value("AAPL"))
                .andExpect(jsonPath("$.requestedQuantity").value(5))
                .andExpect(jsonPath("$.executedQuantity").value(5))
                .andExpect(jsonPath("$.status").value("FILLED"))
                .andExpect(content().string(containsString("\"price\":100.00")))
                .andExpect(content().string(containsString("\"amount\":500.00")));
    }

    @Test
    void shouldReturn201WithAPartiallyFilledOrderWhenAnImmediateOrCancelBuyFillsPartially() throws Exception {
        when(buyStocks.buyStocks(new BuyStocksCommand(PORTFOLIO_ID, "AAPL", 5, OrderType.IMMEDIATE_OR_CANCEL)))
                .thenReturn(buyResult(OrderType.IMMEDIATE_OR_CANCEL, 5, 3, "300.00", OrderStatus.PARTIALLY_FILLED));

        place("""
                {"side": "BUY", "type": "IMMEDIATE_OR_CANCEL", "ticker": "AAPL", "quantity": 5}""")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PARTIALLY_FILLED"))
                .andExpect(jsonPath("$.executedQuantity").value(3))
                .andExpect(content().string(containsString("\"amount\":300.00")));
    }

    @Test
    void shouldReturn201WithACancelledOrderWhenAFillOrKillBuyIsCancelled() throws Exception {
        when(buyStocks.buyStocks(new BuyStocksCommand(PORTFOLIO_ID, "AAPL", 5, OrderType.FILL_OR_KILL)))
                .thenReturn(buyResult(OrderType.FILL_OR_KILL, 5, 0, "0.00", OrderStatus.CANCELLED));

        place("""
                {"side": "BUY", "type": "FILL_OR_KILL", "ticker": "AAPL", "quantity": 5}""")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("CANCELLED"))
                .andExpect(jsonPath("$.executedQuantity").value(0))
                .andExpect(content().string(containsString("\"amount\":0.00")));
    }

    @Test
    void shouldReturn201WithAFilledSellWithoutTypeWhenASellIsPlaced() throws Exception {
        when(sellStocks.sellStocks(new SellStocksCommand(PORTFOLIO_ID, "AAPL", 2))).thenReturn(new OrderResult(
                UUID.randomUUID(), PORTFOLIO_ID, OrderSide.SELL, null, "AAPL", 2, 2,
                new BigDecimal("120.00"), new BigDecimal("240.00"), OrderStatus.FILLED));

        place("""
                {"side": "SELL", "ticker": "AAPL", "quantity": 2}""")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.side").value("SELL"))
                .andExpect(jsonPath("$.type").doesNotExist())
                .andExpect(jsonPath("$.status").value("FILLED"))
                .andExpect(content().string(containsString("\"amount\":240.00")));
        verifyNoInteractions(buyStocks);
    }

    @Test
    void shouldReturn400WhenABuyHasNoType() throws Exception {
        expect400("""
                {"side": "BUY", "ticker": "AAPL", "quantity": 5}""", "type");
    }

    @Test
    void shouldReturn400WhenASellHasAType() throws Exception {
        expect400("""
                {"side": "SELL", "type": "FILL_OR_KILL", "ticker": "AAPL", "quantity": 5}""", "type");
    }

    @Test
    void shouldReturn400WhenTheSideIsUnknownOrMissing() throws Exception {
        expect400("""
                {"side": "HOLD", "ticker": "AAPL", "quantity": 5}""", "side");
        expect400("""
                {"ticker": "AAPL", "quantity": 5}""", "side");
    }

    @Test
    void shouldReturn400WhenTheTypeIsUnknown() throws Exception {
        expect400("""
                {"side": "BUY", "type": "LIMIT", "ticker": "AAPL", "quantity": 5}""", "type");
    }

    @Test
    void shouldReturn400WhenTheTickerIsMissingOrBlank() throws Exception {
        expect400("""
                {"side": "SELL", "quantity": 5}""", "ticker");
        expect400("""
                {"side": "SELL", "ticker": " ", "quantity": 5}""", "ticker");
    }

    @ParameterizedTest
    @ValueSource(strings = {"0", "-1", "2.5", "null"})
    void shouldReturn400WhenTheQuantityIsNotAPositiveWholeNumber(String quantity) throws Exception {
        expect400("""
                {"side": "BUY", "type": "FILL_OR_KILL", "ticker": "AAPL", "quantity": %s}""".formatted(quantity),
                "quantity");
    }

    @Test
    void shouldAcceptAWholeQuantityWrittenWithTrailingZeros() throws Exception {
        when(buyStocks.buyStocks(new BuyStocksCommand(PORTFOLIO_ID, "AAPL", 5, OrderType.FILL_OR_KILL)))
                .thenReturn(buyResult(OrderType.FILL_OR_KILL, 5, 5, "500.00", OrderStatus.FILLED));

        place("""
                {"side": "BUY", "type": "FILL_OR_KILL", "ticker": "AAPL", "quantity": 5.0}""")
                .andExpect(status().isCreated());
    }

    @Test
    void shouldReturn404WhenThePortfolioIsUnknown() throws Exception {
        when(buyStocks.buyStocks(any())).thenThrow(new PortfolioNotFoundException(PORTFOLIO_ID));

        place("""
                {"side": "BUY", "type": "FILL_OR_KILL", "ticker": "AAPL", "quantity": 5}""")
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    void shouldReturn422WhenTheFundsAreInsufficient() throws Exception {
        when(buyStocks.buyStocks(any())).thenThrow(new InsufficientFundsException(
                UUID.randomUUID(), new BigDecimal("300.00"), new BigDecimal("250.00")));

        place("""
                {"side": "BUY", "type": "IMMEDIATE_OR_CANCEL", "ticker": "AAPL", "quantity": 5}""")
                .andExpect(status().isUnprocessableContent())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(422));
    }

    @Test
    void shouldReturn422WhenSellingMoreThanHeld() throws Exception {
        when(sellStocks.sellStocks(any())).thenThrow(new InsufficientHoldingsException("AAPL", 6, 5));

        place("""
                {"side": "SELL", "ticker": "AAPL", "quantity": 6}""")
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.status").value(422));
    }

    @Test
    void shouldReturn422WhenTheTickerIsGovt() throws Exception {
        when(buyStocks.buyStocks(any())).thenThrow(new UnknownStockException(Set.of("GOVT")));

        place("""
                {"side": "BUY", "type": "FILL_OR_KILL", "ticker": "GOVT", "quantity": 1}""")
                .andExpect(status().isUnprocessableContent());
    }

    private ResultActions place(String body) throws Exception {
        return mockMvc.perform(post(ORDERS, PORTFOLIO_ID).contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private void expect400(String body, String field) throws Exception {
        place(body)
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.detail").value(containsString(field)));
        verifyNoInteractions(buyStocks, sellStocks);
    }

    private static OrderResult buyResult(OrderType type, long requested, long executed, String amount,
                                         OrderStatus status) {
        return new OrderResult(UUID.randomUUID(), PORTFOLIO_ID, OrderSide.BUY, type, "AAPL", requested, executed,
                new BigDecimal("100.00"), new BigDecimal(amount), status);
    }
}
