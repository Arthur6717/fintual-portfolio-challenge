package com.challenge.fintual.accounts.application.ports.in;

import com.challenge.fintual.accounts.domain.exceptions.AccountNotFoundException;
import com.challenge.fintual.accounts.domain.exceptions.InsufficientFundsException;

/**
 * Takes money from an account's {@code GOVT} balance: the cost of a buy (FR-004). Atomic inside Accounts: the
 * check and the change happen together, so concurrent decreases never overspend (NFR-003; research R7).
 */
public interface DecreaseBalancePort {

    /**
     * @return the new balance
     * @throws InsufficientFundsException if the amount exceeds the balance; nothing changes
     * @throws AccountNotFoundException   if the account does not exist
     */
    Balance decreaseBalance(DecreaseBalanceCommand command);
}
