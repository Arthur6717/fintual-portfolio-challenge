package com.challenge.fintual.portfoliomanagement.infrastructure.acl;

import com.challenge.fintual.accounts.application.ports.in.DecreaseBalanceCommand;
import com.challenge.fintual.accounts.application.ports.in.DecreaseBalancePort;
import com.challenge.fintual.accounts.application.ports.in.GetBalancePort;
import com.challenge.fintual.accounts.application.ports.in.GetBalanceQuery;
import com.challenge.fintual.accounts.application.ports.in.IncreaseBalanceCommand;
import com.challenge.fintual.accounts.application.ports.in.IncreaseBalancePort;
import com.challenge.fintual.portfoliomanagement.application.ports.out.AccountBalances;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * {@link AccountBalances} over Accounts' inbound ports: the only way Portfolio Management reaches Accounts
 * (architecture.md, "Between contexts"). Each change is atomic inside Accounts.
 */
@Component
public class AccountsAccountBalances implements AccountBalances {

    private final GetBalancePort getBalance;
    private final DecreaseBalancePort decreaseBalance;
    private final IncreaseBalancePort increaseBalance;

    public AccountsAccountBalances(GetBalancePort getBalance, DecreaseBalancePort decreaseBalance,
                                   IncreaseBalancePort increaseBalance) {
        this.getBalance = getBalance;
        this.decreaseBalance = decreaseBalance;
        this.increaseBalance = increaseBalance;
    }

    @Override
    public BigDecimal balanceOf(UUID accountId) {
        return getBalance.getBalance(new GetBalanceQuery(accountId)).amount();
    }

    @Override
    public BigDecimal decrease(UUID accountId, BigDecimal amount) {
        return decreaseBalance.decreaseBalance(new DecreaseBalanceCommand(accountId, amount)).amount();
    }

    @Override
    public BigDecimal increase(UUID accountId, BigDecimal amount) {
        return increaseBalance.increaseBalance(new IncreaseBalanceCommand(accountId, amount)).amount();
    }
}
