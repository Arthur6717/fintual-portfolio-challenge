package com.challenge.fintual.portfoliomanagement.domain;

import com.challenge.fintual.portfoliomanagement.domain.exceptions.InvalidAllocationException;
import com.challenge.fintual.shared.domain.Amounts;
import com.challenge.fintual.shared.domain.Tickers;

import java.math.BigDecimal;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.SequencedSet;
import java.util.UUID;

/**
 * The target allocation of a portfolio: the weight, in percent, each stock should have in the invested value
 * (FR-011; e.g. 40.00 {@code META}, 60.00 {@code AAPL}). It is validated as a whole when it is defined, never
 * during the rebalance (FR-007), and replaced as a whole.
 *
 * <p>Invariants (violations throw {@link InvalidAllocationException}): non-empty; each weight greater than 0
 * with at most two decimals; weights adding up to exactly 100.00; never {@code GOVT}, which is the account's
 * uninvested balance and never part of an allocation (FR-007); no ticker twice. That the tickers are in the
 * stock catalog is checked by the use case through Market Data, since the domain does not know the catalog.
 *
 * <p>Immutable: weights are kept in the order given, normalized to two decimals ({@code 40 → 40.00}). It can
 * therefore be shared by a portfolio and its copies.
 */
public final class TargetAllocation {

    private static final BigDecimal HUNDRED = new BigDecimal("100.00");

    /** One requested (ticker, weight) pair, as received; checked by {@link #of(List)}. */
    public record Weight(String ticker, BigDecimal weight) {
    }

    private final UUID id;
    private final Map<String, BigDecimal> weights;

    private TargetAllocation(UUID id, Map<String, BigDecimal> weights) {
        this.id = id;
        this.weights = Collections.unmodifiableMap(weights);
    }

    /**
     * A new allocation from (ticker, weight) pairs, taken as a list so a duplicate ticker can be detected.
     *
     * @throws InvalidAllocationException if any invariant is broken
     */
    public static TargetAllocation of(List<Weight> entries) {
        if (entries == null || entries.isEmpty()) {
            throw new InvalidAllocationException("An allocation needs at least one weight");
        }
        Map<String, BigDecimal> weights = new LinkedHashMap<>();
        BigDecimal total = BigDecimal.ZERO;
        for (Weight entry : entries) {
            if (entry == null || entry.ticker() == null || entry.ticker().isBlank() || entry.weight() == null) {
                throw new InvalidAllocationException("Every weight needs a ticker and a value");
            }
            String ticker = entry.ticker();
            BigDecimal weight = entry.weight();
            if (Tickers.GOVT.equals(ticker)) {
                throw new InvalidAllocationException(Tickers.GOVT + " is never part of an allocation");
            }
            if (weight.signum() <= 0) {
                throw new InvalidAllocationException(
                        "The weight of " + ticker + " must be greater than 0: " + weight.toPlainString());
            }
            if (!Amounts.hasAtMostTwoDecimals(weight)) {
                throw new InvalidAllocationException("The weight of " + ticker + " must have at most "
                        + Amounts.SCALE + " decimals: " + weight.toPlainString());
            }
            if (weights.putIfAbsent(ticker, Amounts.normalize(weight)) != null) {
                throw new InvalidAllocationException(ticker + " appears more than once in the allocation");
            }
            total = total.add(weight);
        }
        if (total.compareTo(HUNDRED) != 0) {
            throw new InvalidAllocationException(
                    "The weights must add up to exactly 100.00, got " + Amounts.normalize(total).toPlainString());
        }
        return new TargetAllocation(UUID.randomUUID(), weights);
    }

    public UUID id() {
        return id;
    }

    /** Ticker → weight in percent with two decimals, in the order given. */
    public Map<String, BigDecimal> weights() {
        return weights;
    }

    /** The allocated tickers, in the order given. */
    public SequencedSet<String> tickers() {
        return Collections.unmodifiableSequencedSet(new LinkedHashSet<>(weights.keySet()));
    }
}
