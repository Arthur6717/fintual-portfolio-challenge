package com.challenge.fintual.accounts.application.usecases;

import com.challenge.fintual.accounts.application.ports.in.Balance;
import com.challenge.fintual.accounts.application.ports.in.GetBalanceQuery;
import com.challenge.fintual.accounts.application.ports.out.AccountRepository;
import com.challenge.fintual.accounts.domain.Account;
import com.challenge.fintual.accounts.domain.exceptions.AccountNotFoundException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class GetBalanceUseCaseTest {

    @Mock
    private AccountRepository accounts;

    @Test
    void shouldReturnTheBalanceWhenTheAccountExists() {
        Account account = Account.open(UUID.randomUUID(), new BigDecimal("321.10"));
        when(accounts.findById(account.id())).thenReturn(Optional.of(account));

        Balance balance = new GetBalanceUseCase(accounts).getBalance(new GetBalanceQuery(account.id()));

        assertThat(balance).isEqualTo(new Balance(account.id(), new BigDecimal("321.10")));
    }

    @Test
    void shouldRejectTheQueryWhenTheAccountIsUnknown() {
        UUID unknown = UUID.randomUUID();
        when(accounts.findById(unknown)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> new GetBalanceUseCase(accounts).getBalance(new GetBalanceQuery(unknown)))
                .isInstanceOf(AccountNotFoundException.class);
    }
}
