package com.challenge.fintual.marketdata.application.ports.out;

import com.challenge.fintual.marketdata.domain.StockAvailability;

import java.util.Optional;
import java.util.function.Function;

/**
 * The units available per stock, shared by every investor (FR-010).
 *
 * <p>Thread safety (NFR-003; research R7) lives here, not in the domain: {@link #update} applies a change to one
 * ticker atomically, so concurrent reservations of a stock never take more units than are available.
 */
public interface StockAvailabilityRepository {

    /** A copy of the stock's availability, or empty when the ticker has none. */
    Optional<StockAvailability> findByTicker(String ticker);

    /**
     * Applies {@code change} to the ticker's availability atomically with respect to every other update of the
     * same ticker, and stores the result. If {@code change} throws, nothing is stored. The change must be a pure
     * domain operation: it never calls another context or repository, so no lock cycle can form.
     *
     * @return what {@code change} returned
     * @throws IllegalArgumentException if the ticker has no availability (callers check the catalog first)
     */
    <T> T update(String ticker, Function<StockAvailability, T> change);
}
