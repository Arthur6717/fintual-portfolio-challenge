package com.challenge.fintual.portfoliomanagement.domain.exceptions;

import com.challenge.fintual.shared.domain.exceptions.DomainException;

/**
 * A target allocation breaks one of its rules (FR-011, FR-007): it is empty, a weight is 0 or less or has
 * more than two decimals, the weights do not add up to exactly 100.00, it includes {@code GOVT}, or a ticker
 * appears twice. The previous allocation stays in force. Mapped to 422 (research R9).
 */
public class InvalidAllocationException extends DomainException {

    public InvalidAllocationException(String message) {
        super(message);
    }
}
