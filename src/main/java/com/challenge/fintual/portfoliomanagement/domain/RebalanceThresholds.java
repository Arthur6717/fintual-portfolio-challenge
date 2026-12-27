package com.challenge.fintual.portfoliomanagement.domain;

import java.math.BigDecimal;
import java.util.Objects;

/**
 * The configurable thresholds of the rebalance (FR-007, NFR-009), passed to {@link RebalanceCalculator} as
 * plain values: the domain never reads configuration itself (architecture.md, "Configuration").
 *
 * @param toleranceBand percentage points around each target weight within which no suggestion is made
 * @param moderate      a drop vs. last close greater than this is Moderate (SELL becomes HOLD)
 * @param severe        a drop greater than this is Severe (HOLD)
 * @param extreme       a drop greater than this is Extreme (REVIEW)
 */
public record RebalanceThresholds(BigDecimal toleranceBand, BigDecimal moderate, BigDecimal severe,
                                  BigDecimal extreme) {

    /**
     * @throws IllegalArgumentException if any value is negative or the levels are not strictly ascending
     */
    public RebalanceThresholds {
        Objects.requireNonNull(toleranceBand, "toleranceBand");
        Objects.requireNonNull(moderate, "moderate");
        Objects.requireNonNull(severe, "severe");
        Objects.requireNonNull(extreme, "extreme");
        if (toleranceBand.signum() < 0 || moderate.signum() < 0) {
            throw new IllegalArgumentException("Rebalance thresholds must not be negative");
        }
        if (moderate.compareTo(severe) >= 0 || severe.compareTo(extreme) >= 0) {
            throw new IllegalArgumentException("Price-drop levels must be strictly ascending: moderate "
                    + moderate + ", severe " + severe + ", extreme " + extreme);
        }
    }
}
