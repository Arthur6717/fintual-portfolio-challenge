package com.challenge.fintual.accounts.domain.exceptions;

import com.challenge.fintual.shared.domain.exceptions.DomainException;

import java.util.UUID;

/** An investor already has its single investment account (FR-002). Mapped to 422 (research R9). */
public class AccountAlreadyExistsException extends DomainException {

    public AccountAlreadyExistsException(UUID investorId) {
        super("Investor " + investorId + " already has an account");
    }
}
