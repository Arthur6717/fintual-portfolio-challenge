package com.challenge.fintual.marketdata.application.ports.out;

import java.math.BigDecimal;

/**
 * The random variation applied to a last close to get a current price (FR-006).
 *
 * <p>Kept behind a port so the e2e suite can fix the variations while the real price adapters, cache and
 * latency still run (testing.md, "Predictable e2e"). Implementations must be thread-safe: prices are computed
 * on several threads at once.
 */
public interface PriceVariationSource {

    /**
     * A new variation for one current price of {@code ticker}: a percentage with 2 decimals within the
     * configured bands, never beyond ±90.00 (FR-006, NFR-009). Each call draws again.
     */
    BigDecimal variationFor(String ticker);
}
