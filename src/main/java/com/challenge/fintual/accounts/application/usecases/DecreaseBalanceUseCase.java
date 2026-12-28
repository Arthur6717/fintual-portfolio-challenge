package com.challenge.fintual.accounts.application.usecases;

import com.challenge.fintual.accounts.application.ports.in.Balance;
import com.challenge.fintual.accounts.application.ports.in.DecreaseBalanceCommand;
import com.challenge.fintual.accounts.application.ports.in.DecreaseBalancePort;
import com.challenge.fintual.accounts.application.ports.out.AccountRepository;
import com.challenge.fintual.accounts.domain.exceptions.AccountNotFoundException;
import com.challenge.fintual.shared.domain.annotations.UseCase;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Takes the cost of a buy from an account's {@code GOVT} balance (FR-004). The funds check and the decrease
 * are one atomic repository update, so concurrent decreases never overspend and the balance never goes below
 * 0 (FR-002, NFR-003; research R7). The order that asks for it logs the order and any rejection (research R12).
 */
@UseCase
public class DecreaseBalanceUseCase implements DecreaseBalancePort {

    private static final Logger LOGGER = LoggerFactory.getLogger(DecreaseBalanceUseCase.class);

    private final AccountRepository accounts;

    public DecreaseBalanceUseCase(AccountRepository accounts) {
        this.accounts = accounts;
    }

    @Override
    public Balance decreaseBalance(DecreaseBalanceCommand command) {
        Balance balance = accounts.update(command.accountId(), account -> account.decrease(command.amount()))
                .map(amount -> new Balance(command.accountId(), amount))
                .orElseThrow(() -> new AccountNotFoundException(command.accountId()));
        LOGGER.debug("Balance decreased: accountId={}, amount={}, balance={}",
                command.accountId(), command.amount(), balance.amount());
        return balance;
    }
}
