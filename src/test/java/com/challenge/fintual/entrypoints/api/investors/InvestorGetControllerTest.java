package com.challenge.fintual.entrypoints.api.investors;

import com.challenge.fintual.investors.application.ports.in.InvestorList;
import com.challenge.fintual.investors.application.ports.in.InvestorSummary;
import com.challenge.fintual.investors.application.ports.in.ListInvestorsPort;
import com.challenge.fintual.investors.application.ports.in.ListInvestorsQuery;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.UUID;

import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.hasSize;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** {@code GET /api/v1/investors} (FR-013): 200 with {@code {"investors": [...]}} in the port's order. */
@WebMvcTest(controllers = InvestorGetController.class)
class InvestorGetControllerTest {

    private static final String URL = "/api/v1/investors";

    // Field injection is the standard way to receive MockMvc in a Spring test; production code uses constructors.
    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ListInvestorsPort listInvestors;

    @Test
    void shouldReturn200WithTheInvestorsInThePortOrderWhenListed() throws Exception {
        InvestorSummary bruno = summary("Bruno");
        InvestorSummary ana = summary("Ana");
        when(listInvestors.listInvestors(any())).thenReturn(new InvestorList(List.of(bruno, ana)));

        mockMvc.perform(get(URL))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.investors", hasSize(2)))
                .andExpect(jsonPath("$.investors[0].investorId").value(bruno.investorId().toString()))
                .andExpect(jsonPath("$.investors[0].name").value("Bruno"))
                .andExpect(jsonPath("$.investors[0].accountId").value(bruno.accountId().toString()))
                .andExpect(jsonPath("$.investors[0].portfolioId").value(bruno.portfolioId().toString()))
                .andExpect(jsonPath("$.investors[1].investorId").value(ana.investorId().toString()))
                .andExpect(jsonPath("$.investors[1].name").value("Ana"));
    }

    @Test
    void shouldReturnExactlyTheFourFieldsWhenAnInvestorIsListed() throws Exception {
        when(listInvestors.listInvestors(any())).thenReturn(new InvestorList(List.of(summary("Ana"))));

        mockMvc.perform(get(URL))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.keys()", containsInAnyOrder("investors")))
                .andExpect(jsonPath("$.investors[0].keys()",
                        containsInAnyOrder("investorId", "name", "accountId", "portfolioId")));
    }

    @Test
    void shouldReturnAnEmptyInvestorsArrayWhenThereAreNoInvestors() throws Exception {
        when(listInvestors.listInvestors(any())).thenReturn(new InvestorList(List.of()));

        mockMvc.perform(get(URL))
                .andExpect(status().isOk())
                .andExpect(content().json("{\"investors\":[]}", true));
    }

    @Test
    void shouldIgnoreQueryParametersWhenTheyAreSent() throws Exception {
        InvestorSummary ana = summary("Ana");
        when(listInvestors.listInvestors(any())).thenReturn(new InvestorList(List.of(ana)));

        mockMvc.perform(get(URL).param("page", "2").param("name", "Ana"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.investors", hasSize(1)))
                .andExpect(jsonPath("$.investors[0].investorId").value(ana.investorId().toString()));
        verify(listInvestors).listInvestors(new ListInvestorsQuery());
    }

    private static InvestorSummary summary(String name) {
        return new InvestorSummary(UUID.randomUUID(), name, UUID.randomUUID(), UUID.randomUUID());
    }
}
