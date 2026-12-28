package com.challenge.fintual.entrypoints.api.portfoliomanagement;

import com.challenge.fintual.portfoliomanagement.application.ports.in.GetPortfolioPort;
import com.challenge.fintual.portfoliomanagement.application.ports.in.GetPortfolioQuery;
import com.challenge.fintual.portfoliomanagement.application.ports.in.HoldingView;
import com.challenge.fintual.portfoliomanagement.application.ports.in.PortfolioView;
import com.challenge.fintual.portfoliomanagement.domain.exceptions.PortfolioNotFoundException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** {@code GET /api/v1/portfolios/{id}} (FR-003): 200 with holdings and {@code GOVT} balance; 404 when unknown. */
@WebMvcTest(controllers = PortfolioGetController.class)
class PortfolioGetControllerTest {

    private static final UUID PORTFOLIO_ID = UUID.randomUUID();
    private static final UUID ACCOUNT_ID = UUID.randomUUID();

    // Field injection is the standard way to receive MockMvc in a Spring test; production code uses constructors.
    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private GetPortfolioPort getPortfolio;

    @Test
    void shouldReturn200WithTheHoldingsAndTheGovtBalanceWhenThePortfolioExists() throws Exception {
        when(getPortfolio.getPortfolio(new GetPortfolioQuery(PORTFOLIO_ID))).thenReturn(new PortfolioView(
                PORTFOLIO_ID, ACCOUNT_ID, List.of(new HoldingView("MSFT", 2), new HoldingView("AAPL", 5)),
                new BigDecimal("1000.00")));

        mockMvc.perform(get("/api/v1/portfolios/{id}", PORTFOLIO_ID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.portfolioId").value(PORTFOLIO_ID.toString()))
                .andExpect(jsonPath("$.accountId").value(ACCOUNT_ID.toString()))
                .andExpect(jsonPath("$.holdings[0].ticker").value("AAPL"))
                .andExpect(jsonPath("$.holdings[0].quantity").value(5))
                .andExpect(jsonPath("$.holdings[1].ticker").value("MSFT"))
                .andExpect(jsonPath("$.holdings[1].quantity").value(2))
                .andExpect(content().string(containsString("\"govtBalance\":1000.00")));
    }

    @Test
    void shouldReturnAnEmptyHoldingsListWhenThePortfolioHoldsNothing() throws Exception {
        when(getPortfolio.getPortfolio(new GetPortfolioQuery(PORTFOLIO_ID)))
                .thenReturn(new PortfolioView(PORTFOLIO_ID, ACCOUNT_ID, List.of(), new BigDecimal("0.00")));

        mockMvc.perform(get("/api/v1/portfolios/{id}", PORTFOLIO_ID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.holdings").isEmpty())
                .andExpect(content().string(containsString("\"govtBalance\":0.00")));
    }

    @Test
    void shouldReturn404WhenThePortfolioIsUnknown() throws Exception {
        when(getPortfolio.getPortfolio(new GetPortfolioQuery(PORTFOLIO_ID)))
                .thenThrow(new PortfolioNotFoundException(PORTFOLIO_ID));

        mockMvc.perform(get("/api/v1/portfolios/{id}", PORTFOLIO_ID))
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(404));
    }
}
