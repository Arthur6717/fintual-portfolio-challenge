package com.challenge.fintual.portfoliomanagement.application.ports.out;

import com.challenge.fintual.portfoliomanagement.domain.RebalanceThresholds;

/**
 * The rebalance's configured tolerance band and price-drop levels ({@code portfolio.rebalance.*}; FR-007,
 * NFR-009). Validated at startup, so a running service always has valid thresholds.
 */
@FunctionalInterface
public interface RebalanceSettings {

    RebalanceThresholds thresholds();
}
