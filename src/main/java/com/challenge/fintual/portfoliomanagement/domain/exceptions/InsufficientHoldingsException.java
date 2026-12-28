package com.challenge.fintual.portfoliomanagement.domain.exceptions;

import com.challenge.fintual.shared.domain.exceptions.DomainException;

/**
 * A sale asks for more shares than the portfolio holds, or for a ticker it does not hold: a sale never exceeds
 * the quantity held (FR-003). Mapped to 422 (research R9).
 */
public class InsufficientHoldingsException extends DomainException {

    public InsufficientHoldingsException(String ticker, long requested, long held) {
        super("Insufficient holdings of " + ticker + ": requested " + requested + ", held " + held);
    }
}
