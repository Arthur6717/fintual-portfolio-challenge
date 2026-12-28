package com.challenge.fintual.accounts.application.usecases;

import com.challenge.fintual.accounts.application.ports.in.DepositCommand;
import com.challenge.fintual.accounts.application.ports.in.DepositResult;
import com.challenge.fintual.accounts.application.ports.out.AccountRepository;
import com.challenge.fintual.accounts.application.ports.out.DepositRepository;
import com.challenge.fintual.accounts.domain.Account;
import com.challenge.fintual.accounts.domain.Deposit;
import com.challenge.fintual.accounts.domain.exceptions.AccountNotFoundException;
import com.challenge.fintual.accounts.domain.exceptions.InvalidAmountException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;

import static com.challenge.fintual.accounts.testsupport.AccountRepositoryStubs.applyUpdatesTo;
import static com.challenge.fintual.accounts.testsupport.AccountRepositoryStubs.unknownAccount;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

/** FR-012: a deposit adds money to the account's {@code GOVT} balance and is kept as a minimal record. */
@ExtendWith(MockitoExtension.class)
class DepositUseCaseTest {

    private static final Instant NOW = Instant.parse("2026-12-27T10:15:30Z");

    @Mock
    private AccountRepository accounts;
    @Mock
    private DepositRepository deposits;

    private final Account account = Account.open(UUID.randomUUID(), new BigDecimal("1000.00"));

    private DepositUseCase useCase() {
        return new DepositUseCase(accounts, deposits, Clock.fixed(NOW, ZoneOffset.UTC));
    }

    @Test
    void shouldRecordTheDepositAndReturnTheNewBalanceWhenTheAccountExists() {
        applyUpdatesTo(accounts, account);

        DepositResult result = useCase().deposit(new DepositCommand(account.id(), new BigDecimal("250.50")));

        ArgumentCaptor<Deposit> recorded = ArgumentCaptor.forClass(Deposit.class);
        verify(deposits).save(recorded.capture());
        Deposit deposit = recorded.getValue();
        assertThat(deposit.accountId()).isEqualTo(account.id());
        assertThat(deposit.amount()).isEqualTo(new BigDecimal("250.50"));
        assertThat(deposit.timestamp()).isEqualTo(NOW);
        assertThat(result).isEqualTo(new DepositResult(
                deposit.id(), account.id(), new BigDecimal("250.50"), new BigDecimal("1250.50"), NOW));
        assertThat(account.balance()).isEqualTo(new BigDecimal("1250.50"));
    }

    @Test
    void shouldReturnTheAmountWithTwoDecimalsWhenItHasTrailingZeros() {
        applyUpdatesTo(accounts, account);

        DepositResult result = useCase().deposit(new DepositCommand(account.id(), new BigDecimal("10.500")));

        assertThat(result.amount()).isEqualTo(new BigDecimal("10.50"));
        assertThat(result.balance()).isEqualTo(new BigDecimal("1010.50"));
    }

    @Test
    void shouldRejectTheDepositWhenTheAccountIsUnknown() {
        UUID unknown = UUID.randomUUID();
        unknownAccount(accounts, unknown);

        assertThatThrownBy(() -> useCase().deposit(new DepositCommand(unknown, new BigDecimal("10.00"))))
                .isInstanceOf(AccountNotFoundException.class)
                .hasMessageContaining(unknown.toString());
        verify(deposits, never()).save(any());
    }

    @Test
    void shouldChangeNothingWhenTheAmountIsInvalid() {
        assertThatThrownBy(() -> useCase().deposit(new DepositCommand(account.id(), new BigDecimal("10.555"))))
                .isInstanceOf(InvalidAmountException.class);
        assertThatThrownBy(() -> useCase().deposit(new DepositCommand(account.id(), BigDecimal.ZERO)))
                .isInstanceOf(InvalidAmountException.class);
        verifyNoInteractions(accounts, deposits);
    }

    @Test
    void shouldRecordASecondDepositWhenTheSameRequestIsRetried() {
        applyUpdatesTo(accounts, account);
        DepositCommand command = new DepositCommand(account.id(), new BigDecimal("100.00"));

        DepositResult first = useCase().deposit(command);
        DepositResult second = useCase().deposit(command);

        verify(deposits, times(2)).save(any());
        assertThat(first.depositId()).isNotEqualTo(second.depositId());
        assertThat(second.balance()).isEqualTo(new BigDecimal("1200.00"));
    }
}
