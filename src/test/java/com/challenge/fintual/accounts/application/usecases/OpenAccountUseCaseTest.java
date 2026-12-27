package com.challenge.fintual.accounts.application.usecases;

import com.challenge.fintual.accounts.application.ports.in.OpenAccountCommand;
import com.challenge.fintual.accounts.application.ports.in.OpenedAccount;
import com.challenge.fintual.accounts.application.ports.out.AccountRepository;
import com.challenge.fintual.accounts.domain.Account;
import com.challenge.fintual.accounts.domain.exceptions.AccountAlreadyExistsException;
import com.challenge.fintual.accounts.domain.exceptions.InvalidAmountException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OpenAccountUseCaseTest {

    private static final UUID INVESTOR_ID = UUID.randomUUID();

    @Mock
    private AccountRepository accounts;

    private OpenAccountUseCase useCase() {
        return new OpenAccountUseCase(accounts);
    }

    @Test
    void shouldStoreTheAccountWithItsInitialBalanceWhenOpened() {
        when(accounts.addIfInvestorHasNoAccount(any())).thenReturn(true);

        OpenedAccount opened = useCase().openAccount(new OpenAccountCommand(INVESTOR_ID, new BigDecimal("1000")));

        ArgumentCaptor<Account> stored = ArgumentCaptor.forClass(Account.class);
        verify(accounts).addIfInvestorHasNoAccount(stored.capture());
        assertThat(stored.getValue().id()).isEqualTo(opened.accountId());
        assertThat(stored.getValue().investorId()).isEqualTo(INVESTOR_ID);
        assertThat(stored.getValue().balance()).isEqualTo(new BigDecimal("1000.00"));
    }

    @Test
    void shouldRejectASecondAccountWhenTheInvestorAlreadyHasOne() {
        when(accounts.addIfInvestorHasNoAccount(any())).thenReturn(false);

        assertThatThrownBy(() -> useCase().openAccount(new OpenAccountCommand(INVESTOR_ID, BigDecimal.TEN)))
                .isInstanceOf(AccountAlreadyExistsException.class)
                .hasMessageContaining(INVESTOR_ID.toString());
    }

    @Test
    void shouldStoreNothingWhenTheInitialBalanceIsNegative() {
        assertThatThrownBy(() -> useCase().openAccount(new OpenAccountCommand(INVESTOR_ID, new BigDecimal("-1"))))
                .isInstanceOf(InvalidAmountException.class);
        verifyNoInteractions(accounts);
    }
}
