package com.challenge.fintual.accounts.testsupport;

import com.challenge.fintual.accounts.application.ports.out.AccountRepository;
import com.challenge.fintual.accounts.domain.Account;

import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

/** Mockito stubbings shared by the Accounts use-case tests. */
public final class AccountRepositoryStubs {

    private AccountRepositoryStubs() {
    }

    /** Makes the mocked {@code update} apply each change to {@code account}, as the real repository would. */
    @SuppressWarnings("unchecked")
    public static void applyUpdatesTo(AccountRepository repository, Account account) {
        when(repository.update(eq(account.id()), any())).thenAnswer(invocation ->
                Optional.of(((Function<Account, Object>) invocation.getArgument(1)).apply(account)));
    }

    /** Makes the mocked {@code update} report that the account does not exist. */
    public static void unknownAccount(AccountRepository repository, UUID accountId) {
        when(repository.update(eq(accountId), any())).thenReturn(Optional.empty());
    }
}
