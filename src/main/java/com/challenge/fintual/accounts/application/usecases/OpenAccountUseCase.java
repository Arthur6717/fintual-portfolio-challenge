package com.challenge.fintual.accounts.application.usecases;

import com.challenge.fintual.accounts.application.ports.in.OpenAccountCommand;
import com.challenge.fintual.accounts.application.ports.in.OpenAccountPort;
import com.challenge.fintual.accounts.application.ports.in.OpenedAccount;
import com.challenge.fintual.accounts.application.ports.out.AccountRepository;
import com.challenge.fintual.accounts.domain.Account;
import com.challenge.fintual.accounts.domain.exceptions.AccountAlreadyExistsException;
import com.challenge.fintual.accounts.domain.exceptions.InvalidAmountException;
import com.challenge.fintual.shared.domain.annotations.UseCase;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Opens the single account of an investor with its initial {@code GOVT} balance (FR-001, FR-002). The
 * one-account-per-investor check and the save are a single atomic repository operation (NFR-003).
 */
@UseCase
public class OpenAccountUseCase implements OpenAccountPort {

    private static final Logger LOGGER = LoggerFactory.getLogger(OpenAccountUseCase.class);

    private final AccountRepository accounts;

    public OpenAccountUseCase(AccountRepository accounts) {
        this.accounts = accounts;
    }

    @Override
    public OpenedAccount openAccount(OpenAccountCommand command) {
        Account account;
        try {
            account = Account.open(command.investorId(), command.initialBalance());
        } catch (InvalidAmountException rejected) {
            LOGGER.info("Account opening rejected: investorId={}, initialBalance={}, reason={}",
                    command.investorId(), command.initialBalance().toPlainString(), rejected.getMessage());
            throw rejected;
        }
        if (!accounts.addIfInvestorHasNoAccount(account)) {
            LOGGER.info("Account opening rejected: investorId={} already has an account", command.investorId());
            throw new AccountAlreadyExistsException(command.investorId());
        }
        LOGGER.info("Account opened: accountId={}, investorId={}, balance={}",
                account.id(), account.investorId(), account.balance());
        return new OpenedAccount(account.id());
    }
}
