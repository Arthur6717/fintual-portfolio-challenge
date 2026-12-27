package com.challenge.fintual.accounts.application.ports.in;

import com.challenge.fintual.accounts.domain.exceptions.AccountNotFoundException;
import com.challenge.fintual.accounts.domain.exceptions.InvalidAmountException;

/**
 * Deposits money into an account's {@code GOVT} balance and keeps a record of it (FR-012). It lives entirely
 * in Accounts and calls no other context; the balance increase is atomic, so concurrent deposits never lose
 * an update (NFR-003). There is no idempotency: a retried request is a second deposit.
 */
public interface DepositPort {

    /**
     * @throws AccountNotFoundException if the account does not exist
     * @throws InvalidAmountException   if the amount is not positive or has more than two decimals
     */
    DepositResult deposit(DepositCommand command);
}
