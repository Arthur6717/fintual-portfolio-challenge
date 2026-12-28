package com.challenge.fintual.entrypoints.api.portfoliomanagement;

import com.challenge.fintual.portfoliomanagement.application.ports.in.AllocationView;
import com.challenge.fintual.portfoliomanagement.application.ports.in.SetAllocationCommand;
import com.challenge.fintual.portfoliomanagement.application.ports.in.SetAllocationPort;
import com.challenge.fintual.portfoliomanagement.application.ports.in.WeightEntry;
import com.challenge.fintual.portfoliomanagement.domain.exceptions.InvalidAllocationException;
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
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * {@code PUT /api/v1/portfolios/{id}/allocation} (FR-011): 200 with the stored weights; 400 for a missing or
 * malformed body; 404 for an unknown portfolio; 422 when the allocation breaks a business rule.
 */
@WebMvcTest(controllers = AllocationPutController.class)
class AllocationPutControllerTest {

    private static final UUID PORTFOLIO_ID = UUID.randomUUID();
    private static final String ALLOCATION = "/api/v1/portfolios/{id}/allocation";

    // Field injection is the standard way to receive MockMvc in a Spring test; production code uses constructors.
    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private SetAllocationPort setAllocation;

    @Test
    void shouldReturn200WithTheStoredWeightsWhenTheAllocationIsAccepted() throws Exception {
        List<WeightEntry> weights = List.of(
                new WeightEntry("META", new BigDecimal("40")), new WeightEntry("AAPL", new BigDecimal("60.00")));
        when(setAllocation.setAllocation(new SetAllocationCommand(PORTFOLIO_ID, weights))).thenReturn(
                new AllocationView(PORTFOLIO_ID, List.of(new WeightEntry("META", new BigDecimal("40.00")),
                        new WeightEntry("AAPL", new BigDecimal("60.00")))));

        send("""
                {"weights": [{"ticker": "META", "weight": 40}, {"ticker": "AAPL", "weight": 60.00}]}""")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.portfolioId").value(PORTFOLIO_ID.toString()))
                .andExpect(jsonPath("$.weights[0].ticker").value("META"))
                .andExpect(jsonPath("$.weights[1].ticker").value("AAPL"))
                .andExpect(content().string(containsString("\"weight\":40.00")))
                .andExpect(content().string(containsString("\"weight\":60.00")));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "{}",
            "{\"weights\": null}",
            "{\"weights\": [null]}",
            "{\"weights\": [{\"weight\": 100}]}",
            "{\"weights\": [{\"ticker\": \" \", \"weight\": 100}]}",
            "{\"weights\": [{\"ticker\": \"AAPL\"}]}",
            "{\"weights\": \"AAPL\"}",
            "not json"})
    void shouldReturn400WhenTheBodyIsMissingOrMalformed(String body) throws Exception {
        send(body)
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
        verifyNoInteractions(setAllocation);
    }

    @Test
    void shouldReturn400WhenThereIsNoBody() throws Exception {
        mockMvc.perform(put(ALLOCATION, PORTFOLIO_ID).contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(setAllocation);
    }

    @Test
    void shouldReturn404WhenThePortfolioIsUnknown() throws Exception {
        when(setAllocation.setAllocation(any())).thenThrow(new PortfolioNotFoundException(PORTFOLIO_ID));

        send("""
                {"weights": [{"ticker": "AAPL", "weight": 100}]}""")
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    void shouldReturn422WhenTheWeightsBreakTheAllocationRules() throws Exception {
        when(setAllocation.setAllocation(any())).thenThrow(new InvalidAllocationException("must add up to 100.00"));

        send("""
                {"weights": [{"ticker": "AAPL", "weight": 99.99}]}""")
                .andExpect(status().isUnprocessableContent())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.detail").value(containsString("100.00")));
    }

    @Test
    void shouldReturn422WhenATickerIsUnknown() throws Exception {
        when(setAllocation.setAllocation(any())).thenThrow(new UnknownStockException(Set.of("NOPE")));

        send("""
                {"weights": [{"ticker": "NOPE", "weight": 100}]}""")
                .andExpect(status().isUnprocessableContent());
    }

    private ResultActions send(String body) throws Exception {
        return mockMvc.perform(put(ALLOCATION, PORTFOLIO_ID).contentType(MediaType.APPLICATION_JSON).content(body));
    }
}
