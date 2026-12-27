package com.challenge.fintual.accounts.application.ports.in;

import com.challenge.fintual.accounts.domain.exceptions.AccountNotFoundException;

/**
 * The account's current {@code GOVT} balance (FR-003, FR-004). Used by Portfolio Management for the portfolio
 * view and for the funds check of a buy.
 */
public interface GetBalancePort {

    /**
     * @throws AccountNotFoundException if the account does not exist
     */
    Balance getBalance(GetBalanceQuery query);
}
