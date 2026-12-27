package com.challenge.fintual.entrypoints.jobs.config;

import com.challenge.fintual.shared.domain.Amounts;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.math.BigDecimal;

/**
 * The startup data seeding ({@code seeding.*} in {@code application.yaml}; NFR-008, NFR-009, research R10).
 * Bound in {@code entrypoints/jobs}, next to the seeder that uses it (architecture.md, "Dependencies").
 *
 * <p>Each record validates itself in its compact constructor: an invalid value throws
 * {@link IllegalArgumentException}, binding fails and the application does not start. The rules are those of
 * contracts/configuration.md:
 * <ul>
 *   <li>{@code investors} ≥ 0;</li>
 *   <li>{@code initial-balance}: {@code 0 ≤ min ≤ max}, each with at most 2 decimals;</li>
 *   <li>{@code holdings-per-investor} and {@code units-per-holding}: {@code 1 ≤ min ≤ max}.</li>
 * </ul>
 * The rules that need Market Data ({@code holdings-per-investor.max + 1 ≤} catalog size, and
 * {@code investors × units-per-holding.max ≤ max-units-per-stock}) are checked by the seeder before it creates
 * anything.
 *
 * @param investors           how many investors are seeded on every start
 * @param initialBalance      the range of each investor's initial {@code GOVT} balance, drawn in cents
 * @param holdingsPerInvestor how many distinct stocks each investor holds
 * @param unitsPerHolding     how many whole shares each holding has
 */
@ConfigurationProperties("seeding")
public record SeedingProperties(Integer investors, BalanceRange initialBalance, Range holdingsPerInvestor,
                                Range unitsPerHolding) {

    public SeedingProperties {
        require(investors != null, "seeding.investors is required");
        require(investors >= 0, "seeding.investors must be 0 or more, got " + investors);
        require(initialBalance != null, "seeding.initial-balance is required");
        require(holdingsPerInvestor != null, "seeding.holdings-per-investor is required");
        require(unitsPerHolding != null, "seeding.units-per-holding is required");
    }

    /**
     * @param min the lowest balance, 0 or more, at most 2 decimals
     * @param max the highest balance, at least {@code min}, at most 2 decimals
     */
    public record BalanceRange(BigDecimal min, BigDecimal max) {

        public BalanceRange {
            require(min != null && max != null, "seeding.initial-balance.min and max are required");
            require(min.signum() >= 0, "seeding.initial-balance.min must be 0 or more, got " + min);
            require(Amounts.hasAtMostTwoDecimals(min) && Amounts.hasAtMostTwoDecimals(max),
                    "seeding.initial-balance must have at most 2 decimals, got {min: " + min + ", max: " + max + "}");
            require(min.compareTo(max) <= 0,
                    "seeding.initial-balance must satisfy min ≤ max, got {min: " + min + ", max: " + max + "}");
        }
    }

    /**
     * A whole-number range, both ends included.
     *
     * @param min at least 1
     * @param max at least {@code min}
     */
    public record Range(int min, int max) {

        public Range {
            require(min >= 1, "seeding ranges must have min ≥ 1, got " + min);
            require(min <= max, "seeding ranges must satisfy min ≤ max, got {min: " + min + ", max: " + max + "}");
        }
    }

    private static void require(boolean condition, String message) {
        if (!condition) {
            throw new IllegalArgumentException(message);
        }
    }
}
