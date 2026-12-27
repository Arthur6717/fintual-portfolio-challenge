package com.challenge.fintual.marketdata.application.ports.in;

import java.util.Objects;

/** @param quantity the units given back, positive */
public record ReturnUnitsCommand(String ticker, long quantity) {

    /**
     * @throws IllegalArgumentException if the quantity is not positive
     */
    public ReturnUnitsCommand {
        Objects.requireNonNull(ticker, "ticker");
        if (quantity <= 0) {
            throw new IllegalArgumentException("Quantity must be positive: " + quantity);
        }
    }
}
