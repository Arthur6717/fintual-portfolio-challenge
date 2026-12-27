package com.challenge.fintual.portfoliomanagement.application.ports.in;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * @param portfolioId the portfolio whose allocation is set
 * @param weights     the whole new allocation, in order; each ticker once, adding up to 100.00
 */
public record SetAllocationCommand(UUID portfolioId, List<WeightEntry> weights) {

    public SetAllocationCommand {
        Objects.requireNonNull(portfolioId, "portfolioId");
        Objects.requireNonNull(weights, "weights");
        // List.copyOf rejects null entries, which the domain reports as an invalid allocation instead.
        weights = Collections.unmodifiableList(new ArrayList<>(weights));
    }
}
