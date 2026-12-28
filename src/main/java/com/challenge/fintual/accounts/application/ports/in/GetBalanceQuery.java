package com.challenge.fintual.accounts.application.ports.in;

import java.util.Objects;
import java.util.UUID;

/** @param accountId the account whose balance is wanted */
public record GetBalanceQuery(UUID accountId) {

    public GetBalanceQuery {
        Objects.requireNonNull(accountId, "accountId");
    }
}
