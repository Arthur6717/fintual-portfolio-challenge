package com.challenge.fintual.portfoliomanagement.domain.exceptions;

import com.challenge.fintual.shared.domain.exceptions.DomainException;

/**
 * The startup seeding could not reserve all the units of a holding in Market Data (NFR-008, FR-010): a stock's
 * available units never go below 0, and a seeded holding is reserved all or nothing. It cannot happen once the
 * seeder's feasibility check passes (research R10, R11); if it ever does, startup is aborted.
 *
 * <p>Seeding only: a buy short of units is not an error but a CANCELLED or PARTIALLY_FILLED order (FR-004).
 */
public class InsufficientUnitsException extends DomainException {

    public InsufficientUnitsException(String ticker, long requested, long reserved) {
        super("Insufficient units of " + ticker + " to seed: requested " + requested + ", reserved " + reserved);
    }
}
