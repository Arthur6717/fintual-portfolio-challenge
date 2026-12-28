package com.challenge.fintual.accounts.application.ports.in;

import com.challenge.fintual.accounts.domain.exceptions.AccountAlreadyExistsException;
import com.challenge.fintual.accounts.domain.exceptions.InvalidAmountException;

/**
 * Opens the single investment account of a new investor with its initial {@code GOVT} balance (FR-001, FR-002).
 * Called by Investors while creating an investor.
 */
public interface OpenAccountPort {

    /**
     * @throws InvalidAmountException        if the initial balance is negative or has more than two decimals
     * @throws AccountAlreadyExistsException if the investor already has an account
     */
    OpenedAccount openAccount(OpenAccountCommand command);
}
