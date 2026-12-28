package com.challenge.fintual.accounts.application.usecases;

import com.challenge.fintual.accounts.application.ports.in.Balance;
import com.challenge.fintual.accounts.application.ports.in.IncreaseBalanceCommand;
import com.challenge.fintual.accounts.application.ports.in.IncreaseBalancePort;
import com.challenge.fintual.accounts.application.ports.out.AccountRepository;
import com.challenge.fintual.accounts.domain.exceptions.AccountNotFoundException;
import com.challenge.fintual.shared.domain.annotations.UseCase;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Adds the proceeds of a sell to an account's {@code GOVT} balance (FR-003). One atomic repository update, so
 * it never loses an update against concurrent deposits or buys (NFR-003; research R7).
 */
@UseCase
public class IncreaseBalanceUseCase implements IncreaseBalancePort {

    private static final Logger LOGGER = LoggerFactory.getLogger(IncreaseBalanceUseCase.class);

    private final AccountRepository accounts;

    public IncreaseBalanceUseCase(AccountRepository accounts) {
        this.accounts = accounts;
    }

    @Override
    public Balance increaseBalance(IncreaseBalanceCommand command) {
        Balance balance = accounts.update(command.accountId(), account -> account.increase(command.amount()))
                .map(amount -> new Balance(command.accountId(), amount))
                .orElseThrow(() -> new AccountNotFoundException(command.accountId()));
        LOGGER.debug("Balance increased: accountId={}, amount={}, balance={}",
                command.accountId(), command.amount(), balance.amount());
        return balance;
    }
}
