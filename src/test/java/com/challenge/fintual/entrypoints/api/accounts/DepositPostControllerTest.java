package com.challenge.fintual.entrypoints.api.accounts;

import com.challenge.fintual.accounts.application.ports.in.DepositCommand;
import com.challenge.fintual.accounts.application.ports.in.DepositPort;
import com.challenge.fintual.accounts.application.ports.in.DepositResult;
import com.challenge.fintual.accounts.domain.exceptions.AccountNotFoundException;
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
import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * {@code POST /api/v1/accounts/{id}/deposits} (FR-012): 201 with the deposit and the new balance; 400 for an
 * amount of 0, negative or with more than 2 decimals (never truncated); 404 for an unknown account.
 */
@WebMvcTest(controllers = DepositPostController.class)
class DepositPostControllerTest {

    private static final UUID ACCOUNT_ID = UUID.randomUUID();
    private static final Instant NOW = Instant.parse("2026-12-27T10:15:30Z");

    // Field injection is the standard way to receive MockMvc in a Spring test; production code uses constructors.
    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private DepositPort deposit;

    @Test
    void shouldReturn201WithTheDepositAndTheNewBalanceWhenTheDepositIsRecorded() throws Exception {
        UUID depositId = UUID.randomUUID();
        when(deposit.deposit(any())).thenReturn(new DepositResult(
                depositId, ACCOUNT_ID, new BigDecimal("250.50"), new BigDecimal("1250.50"), NOW));

        send(ACCOUNT_ID, "{\"amount\": 250.50}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.depositId").value(depositId.toString()))
                .andExpect(jsonPath("$.accountId").value(ACCOUNT_ID.toString()))
                .andExpect(jsonPath("$.amount").value(250.50))
                .andExpect(jsonPath("$.balance").value(1250.50))
                .andExpect(jsonPath("$.timestamp").value("2026-12-27T10:15:30Z"));
    }

    @Test
    void shouldAcceptTheAmountAndReturnItWithTwoDecimalsWhenItHasTrailingZeros() throws Exception {
        when(deposit.deposit(any())).thenReturn(new DepositResult(
                UUID.randomUUID(), ACCOUNT_ID, new BigDecimal("10.50"), new BigDecimal("10.50"), NOW));

        send(ACCOUNT_ID, "{\"amount\": 10.500}")
                .andExpect(status().isCreated())
                .andExpect(content().string(containsString("\"amount\":10.50,")));

        ArgumentCaptor<DepositCommand> command = ArgumentCaptor.forClass(DepositCommand.class);
        verify(deposit).deposit(command.capture());
        assertThat(command.getValue()).isEqualTo(new DepositCommand(ACCOUNT_ID, new BigDecimal("10.500")));
    }

    @ParameterizedTest
    @ValueSource(strings = {"{\"amount\": 0}", "{\"amount\": -5.00}", "{\"amount\": 10.555}", "{}"})
    void shouldReturn400AndDepositNothingWhenTheAmountIsInvalid(String body) throws Exception {
        send(ACCOUNT_ID, body)
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
        verifyNoInteractions(deposit);
    }

    @Test
    void shouldReturn404WhenTheAccountIsUnknown() throws Exception {
        UUID unknown = UUID.randomUUID();
        when(deposit.deposit(any())).thenThrow(new AccountNotFoundException(unknown));

        send(unknown, "{\"amount\": 10.00}")
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.detail").value(containsString(unknown.toString())));
    }

    @Test
    void shouldReturn400WhenTheAccountIdIsNotAUuid() throws Exception {
        mockMvc.perform(post("/api/v1/accounts/not-a-uuid/deposits")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"amount\": 10.00}"))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(deposit);
    }

    private ResultActions send(UUID accountId, String body) throws Exception {
        return mockMvc.perform(post("/api/v1/accounts/{accountId}/deposits", accountId)
                .contentType(MediaType.APPLICATION_JSON).content(body));
    }
}
