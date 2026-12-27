package com.challenge.fintual.accounts.application.usecases;

import com.challenge.fintual.accounts.application.ports.in.DepositCommand;
import com.challenge.fintual.accounts.application.ports.in.DepositPort;
import com.challenge.fintual.accounts.application.ports.in.DepositResult;
import com.challenge.fintual.accounts.application.ports.out.AccountRepository;
import com.challenge.fintual.accounts.application.ports.out.DepositRepository;
import com.challenge.fintual.accounts.domain.Deposit;
import com.challenge.fintual.accounts.domain.exceptions.AccountNotFoundException;
import com.challenge.fintual.accounts.domain.exceptions.InvalidAmountException;
import com.challenge.fintual.shared.domain.annotations.UseCase;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.math.BigDecimal;
import java.time.Clock;

/**
 * Deposits money into an account's {@code GOVT} balance and keeps its record (FR-012).
 *
 * <p>Steps: the amount is checked by building the {@link Deposit} (nothing changes when it is invalid); the
 * balance is increased in one atomic repository update; then the record is saved. It calls no other context
 * and takes no order account lock: a deposit only adds money, so it can never leave a buy in progress without
 * funds (architecture.md, "Thread safety"; research R7). Each deposit and each rejection is logged at INFO
 * with its ids and amount (NFR-007; research R12).
 */
@UseCase
public class DepositUseCase implements DepositPort {

    private static final Logger LOGGER = LoggerFactory.getLogger(DepositUseCase.class);

    private final AccountRepository accounts;
    private final DepositRepository deposits;
    private final Clock clock;

    public DepositUseCase(AccountRepository accounts, DepositRepository deposits, Clock clock) {
        this.accounts = accounts;
        this.deposits = deposits;
        this.clock = clock;
    }

    @Override
    public DepositResult deposit(DepositCommand command) {
        Deposit deposit;
        try {
            deposit = Deposit.receive(command.accountId(), command.amount(), clock.instant());
        } catch (InvalidAmountException rejected) {
            LOGGER.info("Deposit rejected: accountId={}, amount={}, reason={}",
                    command.accountId(), command.amount().toPlainString(), rejected.getMessage());
            throw rejected;
        }
        BigDecimal balance = accounts.update(deposit.accountId(), account -> account.increase(deposit.amount()))
                .orElseThrow(() -> {
                    LOGGER.info("Deposit rejected: accountId={}, amount={}, reason=account not found",
                            command.accountId(), deposit.amount());
                    return new AccountNotFoundException(command.accountId());
                });
        deposits.save(deposit);
        LOGGER.info("Deposit recorded: depositId={}, accountId={}, amount={}, balance={}",
                deposit.id(), deposit.accountId(), deposit.amount(), balance);
        return new DepositResult(deposit.id(), deposit.accountId(), deposit.amount(), balance, deposit.timestamp());
    }
}
