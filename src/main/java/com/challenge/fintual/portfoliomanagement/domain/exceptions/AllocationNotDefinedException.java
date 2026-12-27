package com.challenge.fintual.portfoliomanagement.domain.exceptions;

import com.challenge.fintual.shared.domain.exceptions.DomainException;

import java.util.UUID;

/** A portfolio without a target allocation cannot be rebalanced (FR-011). Mapped to 422 (research R9). */
public class AllocationNotDefinedException extends DomainException {

    public AllocationNotDefinedException(UUID portfolioId) {
        super("Portfolio " + portfolioId + " has no target allocation: set one before requesting a rebalance");
    }
}
