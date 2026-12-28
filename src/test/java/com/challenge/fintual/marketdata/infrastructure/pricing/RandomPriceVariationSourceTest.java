package com.challenge.fintual.marketdata.infrastructure.pricing;

import com.challenge.fintual.marketdata.infrastructure.config.MarketDataProperties;
import com.challenge.fintual.marketdata.testsupport.MarketDataPropertiesFixture;
import com.challenge.fintual.shared.infrastructure.config.SimulationProperties;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.math.BigDecimal;
import java.util.List;
import java.util.Random;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Band sampling of FR-006 with the open and closed limits of research R4. Default bands: |v| ≤ 7 (50),
 * ≤ 13 (20), ≤ 20 (10), ≤ 90 (20); each split 50/50 between down and up.
 */
class RandomPriceVariationSourceTest {

    private static final MarketDataProperties PROPERTIES = MarketDataPropertiesFixture.defaults().build();
    private static final List<BigDecimal> BAND_MAXES = List.of(
            new BigDecimal("7.00"), new BigDecimal("13.00"), new BigDecimal("20.00"), new BigDecimal("90.00"));

    /**
     * Each row scripts one draw: the band pick (0–99 over the cumulative probabilities 50/70/80/100), the
     * direction, and whether the value is the lowest or the highest of the band.
     */
    @ParameterizedTest(name = "pick {0}, up {1}, highest {2} → {3}")
    @CsvSource({
            // first band: down covers [-7.00, 0.00], up covers (0.00, 7.00]
            "0,  false, false, 0.00",
            "49, false, true,  -7.00",
            "0,  true,  false, 0.01",
            "49, true,  true,  7.00",
            // second band: down [-13.00, -7.00), up (7.00, 13.00]
            "50, false, false, -7.01",
            "69, false, true,  -13.00",
            "50, true,  false, 7.01",
            "69, true,  true,  13.00",
            // third band: exactly -20.00 is in the down 13–20 band (Severe)
            "70, false, false, -13.01",
            "79, false, true,  -20.00",
            "79, true,  true,  20.00",
            // last band: never beyond ±90.00
            "80, false, false, -20.01",
            "99, false, true,  -90.00",
            "99, true,  true,  90.00"
    })
    void shouldHonourTheOpenAndClosedBandLimitsWhenDrawing(int pick, boolean up, boolean highest, String expected) {
        RandomPriceVariationSource source = new RandomPriceVariationSource(PROPERTIES,
                simulationReturning(new ScriptedRandom(pick, up, highest)));

        BigDecimal variation = source.variationFor("AAPL");

        assertThat(variation).isEqualTo(new BigDecimal(expected));
        assertThat(variation.scale()).isEqualTo(2);
    }

    @Test
    void shouldMatchTheConfiguredProbabilitiesWhenSamplingTenThousandVariations() {
        RandomPriceVariationSource source = new RandomPriceVariationSource(PROPERTIES, new SimulationProperties(42L));
        int samples = 10_000;
        int[] down = new int[BAND_MAXES.size()];
        int[] up = new int[BAND_MAXES.size()];

        for (int i = 0; i < samples; i++) {
            BigDecimal variation = source.variationFor("AAPL");
            assertThat(variation.abs()).isLessThanOrEqualTo(new BigDecimal("90.00"));
            int band = bandOf(variation);
            if (variation.signum() > 0) {
                up[band]++;
            } else {
                down[band]++;
            }
        }

        // FR-006 table: 25/10/5/10 down and up, i.e. half of each configured band probability
        int[] expectedPercent = {25, 10, 5, 10};
        for (int band = 0; band < BAND_MAXES.size(); band++) {
            assertThat(percent(down[band], samples)).as("down band %d", band).isCloseTo(expectedPercent[band], within2());
            assertThat(percent(up[band], samples)).as("up band %d", band).isCloseTo(expectedPercent[band], within2());
        }
    }

    @Test
    void shouldRepeatTheSequenceWhenTheSeedIsFixed() {
        RandomPriceVariationSource first = new RandomPriceVariationSource(PROPERTIES, new SimulationProperties(7L));
        RandomPriceVariationSource second = new RandomPriceVariationSource(PROPERTIES, new SimulationProperties(7L));

        for (int i = 0; i < 100; i++) {
            assertThat(first.variationFor("AAPL")).isEqualTo(second.variationFor("AAPL"));
        }
    }

    /** The band of a variation: the first whose max is ≥ |v| (down bands are closed at their far end). */
    private static int bandOf(BigDecimal variation) {
        for (int band = 0; band < BAND_MAXES.size(); band++) {
            if (variation.abs().compareTo(BAND_MAXES.get(band)) <= 0) {
                return band;
            }
        }
        throw new AssertionError("Variation beyond every band: " + variation);
    }

    private static double percent(int count, int samples) {
        return count * 100.0 / samples;
    }

    private static org.assertj.core.data.Offset<Double> within2() {
        return org.assertj.core.data.Offset.offset(2.0);
    }

    private static SimulationProperties simulationReturning(Random random) {
        SimulationProperties simulation = mock(SimulationProperties.class);
        when(simulation.randomFor(RandomPriceVariationSource.RANDOM_PURPOSE)).thenReturn(random);
        return simulation;
    }

    /** A {@link Random} that returns one scripted band pick, direction and position inside the band. */
    private static final class ScriptedRandom extends Random {

        private final int pick;
        private final boolean up;
        private final boolean highest;

        ScriptedRandom(int pick, boolean up, boolean highest) {
            this.pick = pick;
            this.up = up;
            this.highest = highest;
        }

        @Override
        public int nextInt(int bound) {
            return pick;
        }

        @Override
        public boolean nextBoolean() {
            return up;
        }

        @Override
        public long nextLong(long origin, long bound) {
            return highest ? bound - 1 : origin;
        }
    }
}
