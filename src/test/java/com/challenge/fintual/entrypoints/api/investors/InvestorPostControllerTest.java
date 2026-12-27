package com.challenge.fintual.entrypoints.api.investors;

import com.challenge.fintual.investors.application.ports.in.CreateInvestorCommand;
import com.challenge.fintual.investors.application.ports.in.CreateInvestorPort;
import com.challenge.fintual.investors.application.ports.in.CreatedInvestor;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.math.BigDecimal;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** {@code POST /api/v1/investors} (FR-001): 201 with the three ids; 400 for invalid input. */
@WebMvcTest(controllers = InvestorPostController.class)
class InvestorPostControllerTest {

    private static final String URL = "/api/v1/investors";

    // Field injection is the standard way to receive MockMvc in a Spring test; production code uses constructors.
    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private CreateInvestorPort createInvestor;

    @Test
    void shouldReturn201WithTheThreeIdsWhenTheInvestorIsCreated() throws Exception {
        CreatedInvestor created = new CreatedInvestor(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID());
        when(createInvestor.createInvestor(any())).thenReturn(created);

        send("{\"name\": \"Ana\", \"initialBalance\": 1000.00}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.investorId").value(created.investorId().toString()))
                .andExpect(jsonPath("$.accountId").value(created.accountId().toString()))
                .andExpect(jsonPath("$.portfolioId").value(created.portfolioId().toString()));
    }

    @Test
    void shouldPassTheInitialBalanceUntouchedWhenItHasNoDecimals() throws Exception {
        when(createInvestor.createInvestor(any()))
                .thenReturn(new CreatedInvestor(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID()));

        send("{\"name\": \" Ana \", \"initialBalance\": 1000}").andExpect(status().isCreated());

        // The domain normalizes 1000 to 1000.00 (AccountTest); the controller never truncates or rescales.
        ArgumentCaptor<CreateInvestorCommand> command = ArgumentCaptor.forClass(CreateInvestorCommand.class);
        verify(createInvestor).createInvestor(command.capture());
        assertThat(command.getValue().name()).isEqualTo("Ana");
        assertThat(command.getValue().initialBalance()).isEqualTo(new BigDecimal("1000"));
    }

    @Test
    void shouldAcceptTheInvestorWhenTheInitialBalanceIsZero() throws Exception {
        when(createInvestor.createInvestor(any()))
                .thenReturn(new CreatedInvestor(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID()));

        send("{\"name\": \"Ana\", \"initialBalance\": 0.00}").andExpect(status().isCreated());
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "{\"initialBalance\": 1000.00}",
            "{\"name\": \"   \", \"initialBalance\": 1000.00}",
            "{\"name\": \"Ana\"}",
            "{\"name\": \"Ana\", \"initialBalance\": -0.01}",
            "{\"name\": \"Ana\", \"initialBalance\": 10.555}",
            "{\"name\": \"Ana\", \"initialBalance\": \"lots\"}"
    })
    void shouldReturn400AndCreateNothingWhenTheRequestIsInvalid(String body) throws Exception {
        send(body)
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(400));
        verifyNoInteractions(createInvestor);
    }

    private ResultActions send(String body) throws Exception {
        return mockMvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON).content(body));
    }
}
