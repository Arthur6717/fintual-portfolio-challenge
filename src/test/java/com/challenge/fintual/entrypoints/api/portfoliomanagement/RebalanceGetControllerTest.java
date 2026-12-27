package com.challenge.fintual.entrypoints.api.portfoliomanagement;

import com.challenge.fintual.portfoliomanagement.application.ports.in.DropLevel;
import com.challenge.fintual.portfoliomanagement.application.ports.in.GetRebalancePort;
import com.challenge.fintual.portfoliomanagement.application.ports.in.GetRebalanceQuery;
import com.challenge.fintual.portfoliomanagement.application.ports.in.RebalanceAction;
import com.challenge.fintual.portfoliomanagement.application.ports.in.RebalanceView;
import com.challenge.fintual.portfoliomanagement.application.ports.in.SuggestionView;
import com.challenge.fintual.portfoliomanagement.domain.exceptions.AllocationNotDefinedException;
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

/**
 * {@code GET /api/v1/portfolios/{id}/rebalance} (FR-007): 200 with the read-only report; 404 for an unknown
 * portfolio; 422 when the portfolio has no allocation (FR-011).
 */
@WebMvcTest(controllers = RebalanceGetController.class)
class RebalanceGetControllerTest {

    private static final UUID PORTFOLIO_ID = UUID.randomUUID();
    private static final String REBALANCE = "/api/v1/portfolios/{id}/rebalance";

    // Field injection is the standard way to receive MockMvc in a Spring test; production code uses constructors.
    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private GetRebalancePort getRebalance;

    @Test
    void shouldReturn200WithTheReportWhenThePortfolioHasAnAllocation() throws Exception {
        when(getRebalance.getRebalance(new GetRebalanceQuery(PORTFOLIO_ID))).thenReturn(new RebalanceView(
                PORTFOLIO_ID, new BigDecimal("1000.00"), List.of(
                new SuggestionView("AAPL", RebalanceAction.SELL, 5, new BigDecimal("500.00"),
                        new BigDecimal("0.00"), DropLevel.NORMAL),
                new SuggestionView("META", RebalanceAction.HOLD, 0, new BigDecimal("0.00"),
                        new BigDecimal("15.00"), DropLevel.SEVERE))));

        mockMvc.perform(get(REBALANCE, PORTFOLIO_ID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.portfolioId").value(PORTFOLIO_ID.toString()))
                .andExpect(content().string(containsString("\"investedValue\":1000.00")))
                .andExpect(jsonPath("$.suggestions[0].ticker").value("AAPL"))
                .andExpect(jsonPath("$.suggestions[0].action").value("SELL"))
                .andExpect(jsonPath("$.suggestions[0].quantity").value(5))
                .andExpect(jsonPath("$.suggestions[0].level").value("NORMAL"))
                .andExpect(content().string(containsString("\"amount\":500.00")))
                .andExpect(jsonPath("$.suggestions[1].action").value("HOLD"))
                .andExpect(jsonPath("$.suggestions[1].quantity").value(0))
                .andExpect(jsonPath("$.suggestions[1].level").value("SEVERE"))
                .andExpect(content().string(containsString("\"dropPercent\":15.00")));
    }

    @Test
    void shouldReturn200WithAnEmptyListWhenNothingIsSuggested() throws Exception {
        when(getRebalance.getRebalance(new GetRebalanceQuery(PORTFOLIO_ID)))
                .thenReturn(new RebalanceView(PORTFOLIO_ID, new BigDecimal("0.00"), List.of()));

        mockMvc.perform(get(REBALANCE, PORTFOLIO_ID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.suggestions").isEmpty())
                .andExpect(content().string(containsString("\"investedValue\":0.00")));
    }

    @Test
    void shouldReturn404WhenThePortfolioIsUnknown() throws Exception {
        when(getRebalance.getRebalance(new GetRebalanceQuery(PORTFOLIO_ID)))
                .thenThrow(new PortfolioNotFoundException(PORTFOLIO_ID));

        mockMvc.perform(get(REBALANCE, PORTFOLIO_ID))
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
    }

    @Test
    void shouldReturn422WhenThePortfolioHasNoAllocation() throws Exception {
        when(getRebalance.getRebalance(new GetRebalanceQuery(PORTFOLIO_ID)))
                .thenThrow(new AllocationNotDefinedException(PORTFOLIO_ID));

        mockMvc.perform(get(REBALANCE, PORTFOLIO_ID))
                .andExpect(status().isUnprocessableContent())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(422));
    }
}
