package com.challenge.fintual.shared.domain.exceptions;

/**
 * An id given in a request path (investor, account, portfolio) does not exist.
 *
 * <p>Each context subclasses it (e.g. {@code PortfolioNotFoundException}). The REST layer maps it to
 * <b>404</b>. It deliberately does <b>not</b> extend {@link DomainException}: an unknown id is not a broken
 * invariant, and keeping the two hierarchies apart means the error mapping never depends on handler
 * specificity (research R9).
 *
 * <p>Ids are trusted as given, with no ownership check (NFR-011), but an unknown one is still rejected, e.g. a
 * deposit to an unknown account (FR-012).
 */
public class NotFoundException extends RuntimeException {

    public NotFoundException(String message) {
        super(message);
    }
}
