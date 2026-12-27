package com.challenge.fintual.accounts.application.usecases;

import com.challenge.fintual.accounts.application.ports.in.Balance;
import com.challenge.fintual.accounts.application.ports.in.GetBalancePort;
import com.challenge.fintual.accounts.application.ports.in.GetBalanceQuery;
import com.challenge.fintual.accounts.application.ports.out.AccountRepository;
import com.challenge.fintual.accounts.domain.exceptions.AccountNotFoundException;
import com.challenge.fintual.shared.domain.annotations.UseCase;

/** The account's current {@code GOVT} balance (FR-003, FR-004): a read of a consistent snapshot. */
@UseCase
public class GetBalanceUseCase implements GetBalancePort {

    private final AccountRepository accounts;

    public GetBalanceUseCase(AccountRepository accounts) {
        this.accounts = accounts;
    }

    @Override
    public Balance getBalance(GetBalanceQuery query) {
        return accounts.findById(query.accountId())
                .map(account -> new Balance(account.id(), account.balance()))
                .orElseThrow(() -> new AccountNotFoundException(query.accountId()));
    }
}
