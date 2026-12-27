package com.challenge.fintual.accounts.application.usecases;

import com.challenge.fintual.accounts.application.ports.in.Balance;
import com.challenge.fintual.accounts.application.ports.in.DecreaseBalanceCommand;
import com.challenge.fintual.accounts.application.ports.out.AccountRepository;
import com.challenge.fintual.accounts.domain.Account;
import com.challenge.fintual.accounts.domain.exceptions.AccountNotFoundException;
import com.challenge.fintual.accounts.domain.exceptions.InsufficientFundsException;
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
class DecreaseBalanceUseCaseTest {

    @Mock
    private AccountRepository accounts;

    private final Account account = Account.open(UUID.randomUUID(), new BigDecimal("1000.00"));

    @Test
    void shouldReturnTheNewBalanceWhenTheFundsCoverTheAmount() {
        applyUpdatesTo(accounts, account);

        Balance balance = new DecreaseBalanceUseCase(accounts)
                .decreaseBalance(new DecreaseBalanceCommand(account.id(), new BigDecimal("600.00")));

        assertThat(balance).isEqualTo(new Balance(account.id(), new BigDecimal("400.00")));
    }

    @Test
    void shouldRejectTheDecreaseWhenTheFundsAreInsufficient() {
        applyUpdatesTo(accounts, account);

        assertThatThrownBy(() -> new DecreaseBalanceUseCase(accounts)
                .decreaseBalance(new DecreaseBalanceCommand(account.id(), new BigDecimal("1000.01"))))
                .isInstanceOf(InsufficientFundsException.class);
        assertThat(account.balance()).isEqualTo(new BigDecimal("1000.00"));
    }

    @Test
    void shouldRejectTheDecreaseWhenTheAccountIsUnknown() {
        UUID unknown = UUID.randomUUID();
        unknownAccount(accounts, unknown);

        assertThatThrownBy(() -> new DecreaseBalanceUseCase(accounts)
                .decreaseBalance(new DecreaseBalanceCommand(unknown, BigDecimal.ONE)))
                .isInstanceOf(AccountNotFoundException.class);
    }
}
