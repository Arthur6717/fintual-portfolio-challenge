package com.challenge.fintual.accounts.domain.exceptions;

import com.challenge.fintual.shared.domain.exceptions.DomainException;

/**
 * An amount breaks the Accounts rules: an initial balance below 0, a deposit or balance change of 0 or less,
 * or any received amount with more than two decimals, which is rejected and never truncated (FR-001, FR-005,
 * FR-012). Mapped to 422; the REST layer already rejects such input with 400 before it gets here.
 */
public class InvalidAmountException extends DomainException {

    public InvalidAmountException(String message) {
        super(message);
    }
}
