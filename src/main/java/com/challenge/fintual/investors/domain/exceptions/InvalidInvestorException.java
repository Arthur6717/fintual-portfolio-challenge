package com.challenge.fintual.investors.domain.exceptions;

import com.challenge.fintual.shared.domain.exceptions.DomainException;

/**
 * An investor breaks its rules: its name is missing or blank (FR-001). Mapped to 422; the REST layer already
 * rejects such input with 400 before it gets here.
 */
public class InvalidInvestorException extends DomainException {

    public InvalidInvestorException(String message) {
        super(message);
    }
}
