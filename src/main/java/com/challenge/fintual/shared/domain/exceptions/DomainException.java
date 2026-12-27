package com.challenge.fintual.shared.domain.exceptions;

/**
 * Base of every broken business invariant, in every context (e.g. {@code InsufficientHoldingsException}).
 *
 * <p>Each context subclasses it in its own {@code domain/exceptions/} package. The REST layer maps any
 * subclass to <b>422 Unprocessable Content</b> (research R9), including an unknown ticker in a request body
 * and a rebalance without an allocation. Unchecked, so it crosses ports without polluting their signatures.
 *
 * <p>Examples by requirement: insufficient funds or holdings (FR-004), an invalid allocation or a rebalance
 * without one (FR-011), an invalid deposit amount (FR-012) and a price that cannot be derived (FR-006).
 */
public abstract class DomainException extends RuntimeException {

    protected DomainException(String message) {
        super(message);
    }
}
