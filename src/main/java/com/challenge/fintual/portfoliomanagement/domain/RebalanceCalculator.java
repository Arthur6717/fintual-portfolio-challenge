package com.challenge.fintual.portfoliomanagement.domain;

import com.challenge.fintual.portfoliomanagement.domain.RebalanceSuggestion.Action;
import com.challenge.fintual.portfoliomanagement.domain.RebalanceSuggestion.Level;
import com.challenge.fintual.shared.domain.Amounts;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.SortedSet;
import java.util.TreeSet;
import java.util.UUID;

/**
 * The rebalance calculation (FR-007; research R8): which stocks to sell and which to buy so a portfolio matches
 * its target allocation. A pure function of plain values, with no side effects: it never buys, sells or saves.
 *
 * <p><b>Why a domain service and not {@code Portfolio.rebalance()}.</b> The challenge asks for "a portfolio
 * rebalance method", but (domain.md, "Why the rebalance is a domain service"):
 * <ul>
 *   <li>it needs data the {@link Portfolio} does not own: current and last close prices (Market Data) and the
 *       tolerance band and drop levels (configuration). As a {@code Portfolio} method, all of it would be passed
 *       into the entity, or the entity would reach outside its context;</li>
 *   <li>it is a read-only calculation that never changes the portfolio, so it is not one of its invariants.
 *       {@code Portfolio} stays focused on its holdings and the rules that protect them;</li>
 *   <li>as a pure function of plain values it is easy to test case by case, and other strategies (e.g.
 *       Markowitz) can be added next to it later without touching {@code Portfolio}.</li>
 * </ul>
 * The challenge's "rebalance method" as seen from the API is {@code GetRebalancePort} / {@code GetRebalanceUseCase}.
 *
 * <p>Steps, for every ticker held or allocated ({@code GOVT} is never either):
 * <ol>
 *   <li>{@code invested = Σ quantity × price}; when it is 0, the report is empty with 0.00;</li>
 *   <li>{@code target = invested × weight / 100} (weight 0 when not allocated, so it is sold entirely) and
 *       {@code diff = target − current}: positive is BUY, negative is SELL;</li>
 *   <li>BUY shares round down, SELL shares round up; a quantity of 0 is omitted;</li>
 *   <li>allocated tickers whose current weight is within the tolerance band of their target are skipped; the
 *       band never applies to tickers absent from the allocation;</li>
 *   <li>the drop vs. last close, truncated to two decimals and never negative, sets the level ("greater than"
 *       each threshold): Moderate turns a SELL into HOLD and keeps a BUY, Severe gives HOLD, Extreme gives
 *       REVIEW; the level only filters a suggestion, it never creates or enlarges one;</li>
 *   <li>amount = quantity × price, truncated; HOLD and REVIEW have quantity 0 and amount 0.00. Suggestions are
 *       listed SELL, BUY, HOLD, REVIEW, each by ticker, so the report is deterministic.</li>
 * </ol>
 * Each ticker's single current price is used in every step (FR-007, clarified). Intermediate divisions keep 10
 * decimals ({@link Amounts#divide}); only final amounts are truncated to 2 (FR-005).
 */
public final class RebalanceCalculator {

    private static final BigDecimal HUNDRED = new BigDecimal("100");
    private static final BigDecimal ZERO_AMOUNT = new BigDecimal("0.00");

    private static final Comparator<RebalanceSuggestion> REPORT_ORDER = Comparator
            .comparing(RebalanceSuggestion::action)
            .thenComparing(RebalanceSuggestion::ticker);

    /**
     * @param holdings      ticker → whole shares held (positive)
     * @param weights       ticker → target weight in percent, adding up to 100 (a validated allocation)
     * @param currentPrices one current price for every ticker held or allocated
     * @param lastCloses    one last close for every ticker held or allocated (FR-006, FR-009)
     * @throws IllegalArgumentException if a ticker held or allocated has no current price or no last close: a
     *                                  precondition, since every catalog ticker has a history (FR-006, NFR-002)
     */
    public RebalanceReport calculate(UUID portfolioId, Map<String, Long> holdings, Map<String, BigDecimal> weights,
                                     Map<String, BigDecimal> currentPrices, Map<String, BigDecimal> lastCloses,
                                     RebalanceThresholds thresholds) {
        Objects.requireNonNull(portfolioId, "portfolioId");
        Objects.requireNonNull(thresholds, "thresholds");
        SortedSet<String> tickers = new TreeSet<>(holdings.keySet());
        tickers.addAll(weights.keySet());
        for (String ticker : tickers) {
            require(currentPrices.containsKey(ticker), "No current price for " + ticker);
            require(lastCloses.containsKey(ticker), "No last close for " + ticker);
        }

        BigDecimal invested = BigDecimal.ZERO;
        for (Map.Entry<String, Long> holding : holdings.entrySet()) {
            invested = invested.add(valueOf(holding.getValue(), currentPrices.get(holding.getKey())));
        }
        if (invested.signum() == 0) {
            return new RebalanceReport(portfolioId, ZERO_AMOUNT, List.of());
        }

        List<RebalanceSuggestion> suggestions = new ArrayList<>();
        for (String ticker : tickers) {
            BigDecimal price = currentPrices.get(ticker);
            BigDecimal current = valueOf(holdings.getOrDefault(ticker, 0L), price);
            boolean allocated = weights.containsKey(ticker);
            BigDecimal targetWeight = weights.getOrDefault(ticker, BigDecimal.ZERO);
            if (allocated && withinBand(current, invested, targetWeight, thresholds.toleranceBand())) {
                continue;
            }
            BigDecimal target = Amounts.divide(invested.multiply(targetWeight), HUNDRED);
            BigDecimal diff = target.subtract(current);
            if (diff.signum() == 0) {
                continue;
            }
            Action action = diff.signum() > 0 ? Action.BUY : Action.SELL;
            BigDecimal shares = Amounts.divide(diff.abs(), price);
            long quantity = action == Action.BUY ? Amounts.wholeSharesDown(shares) : Amounts.wholeSharesUp(shares);
            if (quantity == 0) {
                continue;
            }
            suggestions.add(filtered(ticker, action, quantity, price, lastCloses.get(ticker), thresholds));
        }
        suggestions.sort(REPORT_ORDER);
        return new RebalanceReport(portfolioId, Amounts.truncate(invested), suggestions);
    }

    /** Steps 5 and 6: the drop level filters the calculated suggestion. */
    private static RebalanceSuggestion filtered(String ticker, Action calculated, long quantity, BigDecimal price,
                                                BigDecimal lastClose, RebalanceThresholds thresholds) {
        BigDecimal drop = dropPercent(price, lastClose);
        Level level = levelOf(drop, thresholds);
        Action action = switch (level) {
            case NORMAL -> calculated;
            case MODERATE -> calculated == Action.SELL ? Action.HOLD : calculated;
            case SEVERE -> Action.HOLD;
            case EXTREME -> Action.REVIEW;
        };
        if (action == Action.HOLD || action == Action.REVIEW) {
            return new RebalanceSuggestion(ticker, action, 0, ZERO_AMOUNT, drop, level);
        }
        return new RebalanceSuggestion(ticker, action, quantity, Amounts.truncate(valueOf(quantity, price)), drop,
                level);
    }

    private static boolean withinBand(BigDecimal current, BigDecimal invested, BigDecimal targetWeight,
                                      BigDecimal band) {
        BigDecimal currentWeight = Amounts.divide(current.multiply(HUNDRED), invested);
        return currentWeight.subtract(targetWeight).abs().compareTo(band) <= 0;
    }

    /** {@code (lastClose − price) × 100 / lastClose}, truncated to two decimals; a rise counts as 0.00. */
    private static BigDecimal dropPercent(BigDecimal price, BigDecimal lastClose) {
        BigDecimal drop = Amounts.truncate(Amounts.divide(lastClose.subtract(price).multiply(HUNDRED), lastClose));
        return drop.signum() < 0 ? ZERO_AMOUNT : drop;
    }

    private static Level levelOf(BigDecimal drop, RebalanceThresholds thresholds) {
        if (drop.compareTo(thresholds.extreme()) > 0) {
            return Level.EXTREME;
        }
        if (drop.compareTo(thresholds.severe()) > 0) {
            return Level.SEVERE;
        }
        if (drop.compareTo(thresholds.moderate()) > 0) {
            return Level.MODERATE;
        }
        return Level.NORMAL;
    }

    private static BigDecimal valueOf(long quantity, BigDecimal price) {
        return price.multiply(BigDecimal.valueOf(quantity));
    }

    private static void require(boolean condition, String message) {
        if (!condition) {
            throw new IllegalArgumentException(message);
        }
    }
}
