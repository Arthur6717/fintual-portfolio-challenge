package com.challenge.fintual.marketdata.testsupport;

import com.challenge.fintual.marketdata.infrastructure.config.MarketDataProperties;
import com.challenge.fintual.marketdata.infrastructure.config.MarketDataProperties.Availability;
import com.challenge.fintual.marketdata.infrastructure.config.MarketDataProperties.Band;
import com.challenge.fintual.marketdata.infrastructure.config.MarketDataProperties.Cache;
import com.challenge.fintual.marketdata.infrastructure.config.MarketDataProperties.CurrentPriceSettings;
import com.challenge.fintual.marketdata.infrastructure.config.MarketDataProperties.DecimalRange;
import com.challenge.fintual.marketdata.infrastructure.config.MarketDataProperties.LatencyRange;
import com.challenge.fintual.marketdata.infrastructure.config.MarketDataProperties.PriceHistorySettings;

import java.math.BigDecimal;
import java.util.List;

/**
 * Builds {@link MarketDataProperties} for unit tests, starting from the defaults of {@code application.yaml}
 * (NFR-009) with zero latencies, and changing only what a test needs.
 */
public final class MarketDataPropertiesFixture {

    private long maxUnitsPerStock = 100;
    private LatencyRange currentPriceLatency = new LatencyRange(0, 0);
    private List<Band> bands = List.of(
            new Band(new BigDecimal("7.00"), 50),
            new Band(new BigDecimal("13.00"), 20),
            new Band(new BigDecimal("20.00"), 10),
            new Band(new BigDecimal("90.00"), 20));
    private LatencyRange historyLatency = new LatencyRange(0, 0);
    private DecimalRange dailyVariation = new DecimalRange(new BigDecimal("-7.00"), new BigDecimal("7.00"));
    private DecimalRange startingPrice = new DecimalRange(new BigDecimal("50.00"), new BigDecimal("500.00"));
    private BigDecimal minClose = new BigDecimal("1.00");
    private int cacheCapacity = 50;
    private String file = "";
    private boolean generate = true;

    private MarketDataPropertiesFixture() {
    }

    public static MarketDataPropertiesFixture defaults() {
        return new MarketDataPropertiesFixture();
    }

    public MarketDataPropertiesFixture maxUnitsPerStock(long value) {
        this.maxUnitsPerStock = value;
        return this;
    }

    public MarketDataPropertiesFixture currentPriceLatency(long min, long max) {
        this.currentPriceLatency = new LatencyRange(min, max);
        return this;
    }

    public MarketDataPropertiesFixture historyLatency(long min, long max) {
        this.historyLatency = new LatencyRange(min, max);
        return this;
    }

    public MarketDataPropertiesFixture startingPrice(String min, String max) {
        this.startingPrice = new DecimalRange(new BigDecimal(min), new BigDecimal(max));
        return this;
    }

    public MarketDataPropertiesFixture dailyVariation(String min, String max) {
        this.dailyVariation = new DecimalRange(new BigDecimal(min), new BigDecimal(max));
        return this;
    }

    public MarketDataPropertiesFixture minClose(String value) {
        this.minClose = new BigDecimal(value);
        return this;
    }

    public MarketDataPropertiesFixture cacheCapacity(int value) {
        this.cacheCapacity = value;
        return this;
    }

    public MarketDataPropertiesFixture file(String location, boolean generate) {
        this.file = location;
        this.generate = generate;
        return this;
    }

    public MarketDataProperties build() {
        return new MarketDataProperties(
                new Availability(maxUnitsPerStock),
                new CurrentPriceSettings(currentPriceLatency, bands),
                new PriceHistorySettings(historyLatency, dailyVariation, startingPrice, minClose,
                        new Cache(cacheCapacity), file, generate));
    }
}
