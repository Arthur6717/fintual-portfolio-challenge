package com.challenge.fintual.marketdata.domain;

import java.math.BigDecimal;
import java.util.Objects;

/**
 * One band of the current-price variation (FR-006), derived from configuration (NFR-009).
 *
 * <p>Bands are absolute: a band covers {@code |v|} from the previous band's {@code maxPercent} to its own,
 * and its probability is split 50/50 between down and up. Down band <i>k</i> covers
 * {@code [-max_k, -max_(k-1))} and the first down band is {@code [-max_1, 0.00]}; up band <i>k</i> covers
 * {@code (max_(k-1), max_k]} (research R4). The cross-band rules (ascending, last ≤ 90.00, probabilities adding
 * up to 100) are checked when the configuration binds.
 *
 * @param maxPercent  the band's upper limit of {@code |v|}, in percent
 * @param probability the band's weight, in percent of all draws
 */
public record VariationBand(BigDecimal maxPercent, int probability) {

    public VariationBand {
        Objects.requireNonNull(maxPercent, "maxPercent");
        if (maxPercent.signum() <= 0) {
            throw new IllegalArgumentException("A band's max must be positive: " + maxPercent.toPlainString());
        }
        if (probability <= 0) {
            throw new IllegalArgumentException("A band's probability must be positive: " + probability);
        }
    }
}
