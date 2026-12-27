package com.challenge.fintual.accounts.application.usecases;

import com.challenge.fintual.accounts.application.ports.in.Balance;
import com.challenge.fintual.accounts.application.ports.in.IncreaseBalanceCommand;
import com.challenge.fintual.accounts.application.ports.out.AccountRepository;
import com.challenge.fintual.accounts.domain.Account;
import com.challenge.fintual.accounts.domain.exceptions.AccountNotFoundException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.UUID;

import static com.challenge.fintual.accounts.testsupport.AccountRepositoryStubs.applyUpdatesTo;
import static com.challenge.fintual.accounts.testsupport.AccountRepositoryStubs.unknownAccount;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@ExtendWith(MockitoExtension.class)
class IncreaseBalanceUseCaseTest {

    @Mock
    private AccountRepository accounts;

    @Test
    void shouldReturnTheNewBalanceWhenIncreased() {
        Account account = Account.open(UUID.randomUUID(), new BigDecimal("100.00"));
        applyUpdatesTo(accounts, account);

        Balance balance = new IncreaseBalanceUseCase(accounts)
                .increaseBalance(new IncreaseBalanceCommand(account.id(), new BigDecimal("240.00")));

        assertThat(balance).isEqualTo(new Balance(account.id(), new BigDecimal("340.00")));
    }

    @Test
    void shouldRejectTheIncreaseWhenTheAccountIsUnknown() {
        UUID unknown = UUID.randomUUID();
        unknownAccount(accounts, unknown);

        assertThatThrownBy(() -> new IncreaseBalanceUseCase(accounts)
                .increaseBalance(new IncreaseBalanceCommand(unknown, BigDecimal.ONE)))
                .isInstanceOf(AccountNotFoundException.class);
    }
}
