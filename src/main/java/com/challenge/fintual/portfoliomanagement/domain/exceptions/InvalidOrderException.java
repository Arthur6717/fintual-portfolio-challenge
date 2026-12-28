package com.challenge.fintual.portfoliomanagement.domain.exceptions;

import com.challenge.fintual.shared.domain.exceptions.DomainException;

/**
 * An order breaks a rule of its own, e.g. a quantity that is not a positive whole number of shares (FR-004,
 * FR-005). The REST layer rejects such input with 400 before it gets here; this guards every other caller.
 * Mapped to 422 (research R9).
 */
public class InvalidOrderException extends DomainException {

    public InvalidOrderException(String message) {
        super(message);
    }
}
