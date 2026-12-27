package com.challenge.fintual.accounts.domain;

import com.challenge.fintual.accounts.domain.exceptions.InsufficientFundsException;
import com.challenge.fintual.accounts.domain.exceptions.InvalidAmountException;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * FR-002 and FR-012: an account's balance is never negative, amounts are never truncated, and every stored
 * balance has exactly two decimals (SC-005).
 */
class AccountTest {

    private static final UUID INVESTOR_ID = UUID.randomUUID();

    @Test
    void shouldOpenWithAZeroBalanceWhenTheInitialBalanceIsZero() {
        Account account = Account.open(INVESTOR_ID, new BigDecimal("0.00"));

        assertThat(account.id()).isNotNull();
        assertThat(account.investorId()).isEqualTo(INVESTOR_ID);
        assertThat(account.balance()).isEqualTo(new BigDecimal("0.00"));
    }

    @Test
    void shouldStoreTheBalanceWithTwoDecimalsWhenTheInitialBalanceHasNone() {
        assertThat(Account.open(INVESTOR_ID, new BigDecimal("1000")).balance()).isEqualTo(new BigDecimal("1000.00"));
        assertThat(Account.open(INVESTOR_ID, new BigDecimal("10.500")).balance()).isEqualTo(new BigDecimal("10.50"));
    }

    @Test
    void shouldRejectTheOpeningWhenTheInitialBalanceIsNegative() {
        assertThatThrownBy(() -> Account.open(INVESTOR_ID, new BigDecimal("-0.01")))
                .isInstanceOf(InvalidAmountException.class);
    }

    @Test
    void shouldRejectTheOpeningWhenTheInitialBalanceHasMoreThanTwoDecimals() {
        assertThatThrownBy(() -> Account.open(INVESTOR_ID, new BigDecimal("10.555")))
                .isInstanceOf(InvalidAmountException.class);
    }

    @Test
    void shouldReturnTheNewBalanceWhenIncreased() {
        Account account = Account.open(INVESTOR_ID, new BigDecimal("1000.00"));

        BigDecimal balance = account.increase(new BigDecimal("250.5"));

        assertThat(balance).isEqualTo(new BigDecimal("1250.50"));
        assertThat(account.balance()).isEqualTo(new BigDecimal("1250.50"));
    }

    @Test
    void shouldReturnTheNewBalanceWhenDecreased() {
        Account account = Account.open(INVESTOR_ID, new BigDecimal("1000.00"));

        BigDecimal balance = account.decrease(new BigDecimal("400.25"));

        assertThat(balance).isEqualTo(new BigDecimal("599.75"));
    }

    @Test
    void shouldAllowTheBalanceToReachZeroWhenTheWholeBalanceIsDecreased() {
        Account account = Account.open(INVESTOR_ID, new BigDecimal("500.00"));

        assertThat(account.decrease(new BigDecimal("500.00"))).isEqualTo(new BigDecimal("0.00"));
    }

    @Test
    void shouldRejectTheDecreaseWhenItExceedsTheBalance() {
        Account account = Account.open(INVESTOR_ID, new BigDecimal("500.00"));

        assertThatThrownBy(() -> account.decrease(new BigDecimal("500.01")))
                .isInstanceOf(InsufficientFundsException.class)
                .hasMessageContaining("500.01")
                .hasMessageContaining("500.00");
        assertThat(account.balance()).isEqualTo(new BigDecimal("500.00"));
    }

    @Test
    void shouldRejectTheChangeWhenTheAmountIsNotPositive() {
        Account account = Account.open(INVESTOR_ID, new BigDecimal("500.00"));

        assertThatThrownBy(() -> account.increase(BigDecimal.ZERO)).isInstanceOf(InvalidAmountException.class);
        assertThatThrownBy(() -> account.decrease(new BigDecimal("-1"))).isInstanceOf(InvalidAmountException.class);
        assertThat(account.balance()).isEqualTo(new BigDecimal("500.00"));
    }

    @Test
    void shouldRejectTheChangeWhenTheAmountHasMoreThanTwoDecimals() {
        Account account = Account.open(INVESTOR_ID, new BigDecimal("500.00"));

        assertThatThrownBy(() -> account.increase(new BigDecimal("1.001"))).isInstanceOf(InvalidAmountException.class);
        assertThatThrownBy(() -> account.decrease(new BigDecimal("1.001"))).isInstanceOf(InvalidAmountException.class);
    }

    @Test
    void shouldKeepTheCopyIndependentWhenTheOriginalChanges() {
        Account account = Account.open(INVESTOR_ID, new BigDecimal("100.00"));
        Account copy = account.copy();

        account.increase(new BigDecimal("50.00"));

        assertThat(copy.id()).isEqualTo(account.id());
        assertThat(copy.investorId()).isEqualTo(INVESTOR_ID);
        assertThat(copy.balance()).isEqualTo(new BigDecimal("100.00"));
    }
}
