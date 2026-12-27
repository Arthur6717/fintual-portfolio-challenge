package com.challenge.fintual.investors.infrastructure.acl;

import com.challenge.fintual.accounts.application.ports.in.OpenAccountCommand;
import com.challenge.fintual.accounts.application.ports.in.OpenAccountPort;
import com.challenge.fintual.investors.application.ports.out.AccountOpener;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.UUID;

/** {@link AccountOpener} over Accounts' {@link OpenAccountPort} (architecture.md, "Between contexts"). */
@Component
public class AccountsAccountOpener implements AccountOpener {

    private final OpenAccountPort openAccount;

    public AccountsAccountOpener(OpenAccountPort openAccount) {
        this.openAccount = openAccount;
    }

    @Override
    public UUID open(UUID investorId, BigDecimal initialBalance) {
        return openAccount.openAccount(new OpenAccountCommand(investorId, initialBalance)).accountId();
    }
}
