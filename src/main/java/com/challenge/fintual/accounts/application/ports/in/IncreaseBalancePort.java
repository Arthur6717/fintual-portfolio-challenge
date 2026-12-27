package com.challenge.fintual.accounts.application.ports.in;

import com.challenge.fintual.accounts.domain.exceptions.AccountNotFoundException;

/**
 * Adds money to an account's {@code GOVT} balance: the proceeds of a sell (FR-003). Atomic inside Accounts,
 * so it never loses an update against concurrent deposits or buys (NFR-003; research R7).
 */
public interface IncreaseBalancePort {

    /**
     * @return the new balance
     * @throws AccountNotFoundException if the account does not exist
     */
    Balance increaseBalance(IncreaseBalanceCommand command);
}
