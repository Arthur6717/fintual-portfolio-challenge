package com.challenge.fintual.marketdata.infrastructure.config;

import com.challenge.fintual.marketdata.domain.VariationBand;
import com.challenge.fintual.shared.domain.Amounts;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.math.BigDecimal;
import java.util.List;

/**
 * Market Data's business and simulation parameters ({@code market-data.*} in {@code application.yaml};
 * NFR-009, research R10).
 *
 * <p>Every record validates itself in its compact constructor: an invalid value throws
 * {@link IllegalArgumentException}, binding fails and the application does not start (spec US1 scenario 12).
 * The rules are those of contracts/configuration.md. In addition, every value drawn at random in hundredths
 * (band limits, daily variations, starting prices, the minimum close) must have at most 2 decimals, so that
 * sampling in whole hundredths can reach each limit exactly (research R3, R4).
 *
 * @param availability units per stock (FR-010)
 * @param currentPrice the simulated price API (FR-006, NFR-003)
 * @param priceHistory the simulated history store and its cache (NFR-002, NFR-010)
 */
@ConfigurationProperties("market-data")
public record MarketDataProperties(Availability availability, CurrentPriceSettings currentPrice,
                                   PriceHistorySettings priceHistory) {

    private static final BigDecimal MAX_VARIATION = new BigDecimal("90.00");
    private static final BigDecimal MINUS_HUNDRED = new BigDecimal("-100");
    private static final int TOTAL_PROBABILITY = 100;

    public MarketDataProperties {
        require(availability != null, "market-data.availability is required");
        require(currentPrice != null, "market-data.current-price is required");
        require(priceHistory != null, "market-data.price-history is required");
    }

    /** @param maxUnitsPerStock units of each stock available to all investors together, > 0 (FR-010) */
    public record Availability(long maxUnitsPerStock) {

        public Availability {
            require(maxUnitsPerStock > 0, "market-data.availability.max-units-per-stock must be > 0");
        }
    }

    /** A simulated latency in milliseconds, uniform in {@code [min, max]}; {@code 0 ≤ min ≤ max}. */
    public record LatencyRange(long min, long max) {

        public LatencyRange {
            require(min >= 0 && min <= max, "latency-ms must satisfy 0 ≤ min ≤ max, got {min: " + min + ", max: " + max + "}");
        }
    }

    /** A decimal range with {@code min ≤ max}, both with at most 2 decimals. */
    public record DecimalRange(BigDecimal min, BigDecimal max) {

        public DecimalRange {
            require(min != null && max != null, "a range needs both min and max");
            require(min.compareTo(max) <= 0, "a range must satisfy min ≤ max, got {min: " + min + ", max: " + max + "}");
            require(Amounts.hasAtMostTwoDecimals(min) && Amounts.hasAtMostTwoDecimals(max),
                    "a range's limits must have at most 2 decimals, got {min: " + min + ", max: " + max + "}");
        }
    }

    /** One configured variation band: {@code |v| ≤ max} with {@code probability} percent of the draws (FR-006). */
    public record Band(BigDecimal max, int probability) {

        public Band {
            require(max != null && max.signum() > 0, "a variation band's max must be > 0, got " + max);
            require(Amounts.hasAtMostTwoDecimals(max), "a variation band's max must have at most 2 decimals, got " + max);
            require(probability > 0, "a variation band's probability must be > 0, got " + probability);
        }
    }

    /**
     * @param latencyMs      the price API latency (NFR-003)
     * @param variationBands non-empty; maxes strictly ascending, the last ≤ 90.00; probabilities adding up to 100
     */
    public record CurrentPriceSettings(LatencyRange latencyMs, List<Band> variationBands) {

        public CurrentPriceSettings {
            require(latencyMs != null, "market-data.current-price.latency-ms is required");
            require(variationBands != null && !variationBands.isEmpty(),
                    "market-data.current-price.variation-bands must not be empty");
            variationBands = List.copyOf(variationBands);
            int total = 0;
            for (int i = 0; i < variationBands.size(); i++) {
                total += variationBands.get(i).probability();
                if (i > 0) {
                    require(variationBands.get(i).max().compareTo(variationBands.get(i - 1).max()) > 0,
                            "variation band maxes must be strictly ascending, got " + variationBands);
                }
            }
            require(variationBands.getLast().max().compareTo(MAX_VARIATION) <= 0,
                    "the last variation band's max must be ≤ " + MAX_VARIATION + ", got " + variationBands.getLast().max());
            require(total == TOTAL_PROBABILITY,
                    "variation band probabilities must add up to " + TOTAL_PROBABILITY + ", got " + total);
        }

        /** The bands as the domain sees them, in ascending order. */
        public List<VariationBand> bands() {
            return variationBands.stream().map(band -> new VariationBand(band.max(), band.probability())).toList();
        }
    }

    /**
     * @param latencyMs             the history store latency per read (NFR-002)
     * @param dailyVariationPercent the % change between consecutive closes; {@code min > -100}
     * @param startingPrice         the range of each ticker's first close; {@code min ≥ minClose}
     * @param minClose              the lowest close ever generated, > 0
     * @param cache                 the LRU cache in front of the store (NFR-010)
     * @param file                  technical (research R2): a Spring resource location of the history file; empty
     *                              means a new temp file. Required when {@code generate} is false
     * @param generate              technical (research R2): generate the file at startup (default true), or read it
     *                              as is (the e2e profile only)
     */
    public record PriceHistorySettings(LatencyRange latencyMs, DecimalRange dailyVariationPercent,
                                       DecimalRange startingPrice, BigDecimal minClose, Cache cache,
                                       String file, Boolean generate) {

        public PriceHistorySettings {
            require(latencyMs != null, "market-data.price-history.latency-ms is required");
            require(dailyVariationPercent != null, "market-data.price-history.daily-variation-percent is required");
            require(startingPrice != null, "market-data.price-history.starting-price is required");
            require(cache != null, "market-data.price-history.cache is required");
            require(dailyVariationPercent.min().compareTo(MINUS_HUNDRED) > 0,
                    "market-data.price-history.daily-variation-percent.min must be > -100, got " + dailyVariationPercent.min());
            require(minClose != null && minClose.signum() > 0,
                    "market-data.price-history.min-close must be > 0, got " + minClose);
            require(Amounts.hasAtMostTwoDecimals(minClose),
                    "market-data.price-history.min-close must have at most 2 decimals, got " + minClose);
            require(startingPrice.min().compareTo(minClose) >= 0,
                    "market-data.price-history.starting-price.min must be ≥ min-close, got " + startingPrice.min());
            file = file == null ? "" : file.strip();
            generate = generate == null || generate;
            require(generate || !file.isEmpty(),
                    "market-data.price-history.file is required when generate is false");
        }
    }

    /** @param capacity tickers kept in the LRU cache, > 0 (NFR-010) */
    public record Cache(int capacity) {

        public Cache {
            require(capacity > 0, "market-data.price-history.cache.capacity must be > 0, got " + capacity);
        }
    }

    private static void require(boolean condition, String message) {
        if (!condition) {
            throw new IllegalArgumentException(message);
        }
    }
}
