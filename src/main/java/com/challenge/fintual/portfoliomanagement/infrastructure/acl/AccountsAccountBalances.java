package com.challenge.fintual.portfoliomanagement.infrastructure.acl;

import com.challenge.fintual.accounts.application.ports.in.GetBalancePort;
import com.challenge.fintual.accounts.application.ports.in.GetBalanceQuery;
import com.challenge.fintual.portfoliomanagement.application.ports.out.AccountBalances;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * {@link AccountBalances} over Accounts' inbound ports: the only way Portfolio Management reaches Accounts
 * (architecture.md, "Between contexts").
 */
@Component
public class AccountsAccountBalances implements AccountBalances {

    private final GetBalancePort getBalance;

    public AccountsAccountBalances(GetBalancePort getBalance) {
        this.getBalance = getBalance;
    }

    @Override
    public BigDecimal balanceOf(UUID accountId) {
        return getBalance.getBalance(new GetBalanceQuery(accountId)).amount();
    }
}
