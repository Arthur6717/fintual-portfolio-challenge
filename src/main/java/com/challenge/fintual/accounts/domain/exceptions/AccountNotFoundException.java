package com.challenge.fintual.accounts.domain.exceptions;

import com.challenge.fintual.shared.domain.exceptions.NotFoundException;

import java.util.UUID;

/** No account has the given id (FR-012). Mapped to 404 (research R9). */
public class AccountNotFoundException extends NotFoundException {

    public AccountNotFoundException(UUID accountId) {
        super("Account not found: " + accountId);
    }
}
