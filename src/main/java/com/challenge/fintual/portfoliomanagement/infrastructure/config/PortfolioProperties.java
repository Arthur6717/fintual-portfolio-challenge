package com.challenge.fintual.portfoliomanagement.infrastructure.config;

import com.challenge.fintual.shared.domain.Amounts;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.math.BigDecimal;

/**
 * Portfolio Management's business parameters ({@code portfolio.*} in {@code application.yaml}; NFR-009,
 * research R10). Each record validates itself in its compact constructor: an invalid value throws
 * {@link IllegalArgumentException}, binding fails and the application does not start (spec US4 scenario 13).
 * The rules are those of contracts/configuration.md: the tolerance band is between 0 and 100,
 * {@code 0 ≤ moderate < severe < extreme ≤ 100}, and every value has at most 2 decimals.
 *
 * @param rebalance the rebalance thresholds (FR-007)
 */
@ConfigurationProperties("portfolio")
public record PortfolioProperties(Rebalance rebalance) {

    private static final BigDecimal HUNDRED = new BigDecimal("100");

    public PortfolioProperties {
        require(rebalance != null, "portfolio.rebalance is required");
    }

    /**
     * @param toleranceBand   percentage points around each target weight with no suggestion, 0 to 100
     * @param priceDropLevels the drop thresholds, strictly ascending
     */
    public record Rebalance(BigDecimal toleranceBand, PriceDropLevels priceDropLevels) {

        public Rebalance {
            requirePercent(toleranceBand, "portfolio.rebalance.tolerance-band");
            require(priceDropLevels != null, "portfolio.rebalance.price-drop-levels is required");
        }
    }

    /**
     * Drops vs. last close, in percent, each read as "greater than" (FR-007, step 5).
     *
     * @param moderate a SELL becomes HOLD above it
     * @param severe   any suggestion becomes HOLD above it
     * @param extreme  any suggestion becomes REVIEW above it
     */
    public record PriceDropLevels(BigDecimal moderate, BigDecimal severe, BigDecimal extreme) {

        public PriceDropLevels {
            requirePercent(moderate, "portfolio.rebalance.price-drop-levels.moderate");
            requirePercent(severe, "portfolio.rebalance.price-drop-levels.severe");
            requirePercent(extreme, "portfolio.rebalance.price-drop-levels.extreme");
            require(moderate.compareTo(severe) < 0 && severe.compareTo(extreme) < 0,
                    "portfolio.rebalance.price-drop-levels must satisfy moderate < severe < extreme, got "
                            + "{moderate: " + moderate + ", severe: " + severe + ", extreme: " + extreme + "}");
        }
    }

    private static void requirePercent(BigDecimal value, String key) {
        require(value != null, key + " is required");
        require(value.signum() >= 0 && value.compareTo(HUNDRED) <= 0, key + " must be between 0 and 100, got " + value);
        require(Amounts.hasAtMostTwoDecimals(value), key + " must have at most 2 decimals, got " + value);
    }

    private static void require(boolean condition, String message) {
        if (!condition) {
            throw new IllegalArgumentException(message);
        }
    }
}
