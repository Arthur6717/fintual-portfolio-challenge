package com.challenge.fintual.accounts.domain;

import com.challenge.fintual.accounts.domain.exceptions.InvalidAmountException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * FR-012: a deposit amount is greater than 0 with at most two decimals, never truncated, and stored with
 * exactly two decimals.
 */
class DepositTest {

    private static final UUID ACCOUNT_ID = UUID.randomUUID();
    private static final Instant NOW = Instant.parse("2026-12-27T10:15:30Z");

    @Test
    void shouldKeepTheIdAccountAmountAndTimestampWhenReceived() {
        Deposit deposit = Deposit.receive(ACCOUNT_ID, new BigDecimal("250.50"), NOW);

        assertThat(deposit.id()).isNotNull();
        assertThat(deposit.accountId()).isEqualTo(ACCOUNT_ID);
        assertThat(deposit.amount()).isEqualTo(new BigDecimal("250.50"));
        assertThat(deposit.timestamp()).isEqualTo(NOW);
    }

    @Test
    void shouldStoreTheAmountWithTwoDecimalsWhenItHasTrailingZerosOrNone() {
        assertThat(Deposit.receive(ACCOUNT_ID, new BigDecimal("10.500"), NOW).amount()).isEqualTo(new BigDecimal("10.50"));
        assertThat(Deposit.receive(ACCOUNT_ID, new BigDecimal("10"), NOW).amount()).isEqualTo(new BigDecimal("10.00"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"0", "0.00", "-1", "-0.01", "10.005", "10.555"})
    void shouldRejectTheDepositWhenTheAmountIsNotPositiveOrHasMoreThanTwoDecimals(String amount) {
        assertThatThrownBy(() -> Deposit.receive(ACCOUNT_ID, new BigDecimal(amount), NOW))
                .isInstanceOf(InvalidAmountException.class);
    }

    @Test
    void shouldGiveEachDepositItsOwnIdWhenTheSameAmountIsReceivedTwice() {
        Deposit first = Deposit.receive(ACCOUNT_ID, new BigDecimal("100.00"), NOW);
        Deposit second = Deposit.receive(ACCOUNT_ID, new BigDecimal("100.00"), NOW);

        assertThat(first.id()).isNotEqualTo(second.id());
    }
}
