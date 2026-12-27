package com.challenge.fintual.marketdata.infrastructure.pricing;

import com.challenge.fintual.marketdata.application.ports.out.PriceVariationSource;
import com.challenge.fintual.marketdata.domain.VariationBand;
import com.challenge.fintual.marketdata.infrastructure.config.MarketDataProperties;
import com.challenge.fintual.shared.infrastructure.config.SimulationProperties;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.List;
import java.util.Random;

/**
 * The simulated current-price variation (FR-006; research R4), drawn in three steps:
 * <ol>
 *   <li>a band, by its configured probability;</li>
 *   <li>a direction, 50% down and 50% up;</li>
 *   <li>a value uniform in hundredths of a percent within the band's limits: down band <i>k</i> covers
 *       {@code [-max_k, -max_(k-1))} and the first down band {@code [-max_1, 0.00]}; up band <i>k</i> covers
 *       {@code (max_(k-1), max_k]}. So 0.00 only comes from the first down band, and exactly -20.00 falls in the
 *       down 13–20 band (Severe in FR-007).</li>
 * </ol>
 *
 * <p>Uses its own stream, {@code SimulationProperties.randomFor("current-price")}. {@link Random} is thread-safe;
 * with concurrent draws the order across tickers is not repeatable even with a seed (research R5), which is why
 * e2e replaces this port with fixed variations.
 */
@Component
public class RandomPriceVariationSource implements PriceVariationSource {

    static final String RANDOM_PURPOSE = "current-price";

    private final List<VariationBand> bands;
    private final int totalProbability;
    private final Random random;

    public RandomPriceVariationSource(MarketDataProperties properties, SimulationProperties simulation) {
        this.bands = properties.currentPrice().bands();
        this.totalProbability = bands.stream().mapToInt(VariationBand::probability).sum();
        this.random = simulation.randomFor(RANDOM_PURPOSE);
    }

    @Override
    public BigDecimal variationFor(String ticker) {
        int index = pickBand(random.nextInt(totalProbability));
        long upper = hundredths(bands.get(index).maxPercent());
        long lower = index == 0 ? 0 : hundredths(bands.get(index - 1).maxPercent());
        boolean up = random.nextBoolean();
        // |v| is in (lower, upper], except the first down band, which also includes 0.00.
        long origin = !up && index == 0 ? 0 : lower + 1;
        long magnitude = random.nextLong(origin, upper + 1);
        return BigDecimal.valueOf(up ? magnitude : -magnitude, 2);
    }

    private int pickBand(int draw) {
        int cumulative = 0;
        for (int i = 0; i < bands.size(); i++) {
            cumulative += bands.get(i).probability();
            if (draw < cumulative) {
                return i;
            }
        }
        throw new IllegalStateException("Draw " + draw + " beyond the band probabilities");
    }

    private static long hundredths(BigDecimal percent) {
        return percent.movePointRight(2).longValueExact();
    }
}
