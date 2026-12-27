package com.challenge.fintual.entrypoints.api;

/**
 * A request failed one of the hand-written input checks of {@link RequestChecks} (missing field, non-whole
 * quantity, unknown enum value, amount out of range or with too many decimals). Mapped to <b>400</b>.
 *
 * <p>Entrypoint-only: business rules are enforced in the domain and raise {@code DomainException}s instead
 * (research R9).
 */
public class InvalidRequestException extends RuntimeException {

    public InvalidRequestException(String message) {
        super(message);
    }
}
