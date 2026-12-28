package com.challenge.fintual.portfoliomanagement.domain;

import com.challenge.fintual.portfoliomanagement.domain.RebalanceSuggestion.Action;
import com.challenge.fintual.portfoliomanagement.domain.RebalanceSuggestion.Level;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;

/**
 * FR-007 (research R8): every step, edge case and threshold of the rebalance calculation, with the default
 * thresholds (tolerance band 5.00 points; drop levels 7.00, 13.00 and 20.00, as "greater than").
 */
class RebalanceCalculatorTest {

    private static final UUID PORTFOLIO_ID = UUID.randomUUID();
    private static final RebalanceThresholds DEFAULTS = new RebalanceThresholds(
            new BigDecimal("5.00"), new BigDecimal("7.00"), new BigDecimal("13.00"), new BigDecimal("20.00"));

    private final RebalanceCalculator calculator = new RebalanceCalculator();

    // --- values, differences and quantities (steps 1–3) ---

    @Test
    void shouldSellTheExcessAndBuyTheMissingTickerWhenTheAllocationIsFiftyFifty() {
        Market market = new Market().stock("AAPL", "100.00").stock("META", "50.00");

        RebalanceReport report = calculate(Map.of("AAPL", 10L), weights("AAPL", "50", "META", "50"), market);

        assertThat(report.portfolioId()).isEqualTo(PORTFOLIO_ID);
        assertThat(report.investedValue()).isEqualTo(new BigDecimal("1000.00"));
        assertThat(report.suggestions()).containsExactly(
                suggestion("AAPL", Action.SELL, 5, "500.00", "0.00", Level.NORMAL),
                suggestion("META", Action.BUY, 10, "500.00", "0.00", Level.NORMAL));
    }

    @Test
    void shouldSellTheWholePositionWhenATickerHeldIsNotInTheAllocation() {
        Market market = new Market().stock("AAPL", "100.00").stock("MSFT", "100.00");

        RebalanceReport report = calculate(Map.of("AAPL", 10L, "MSFT", 5L), weights("AAPL", "100"), market);

        assertThat(report.suggestions()).containsExactly(
                suggestion("MSFT", Action.SELL, 5, "500.00", "0.00", Level.NORMAL),
                suggestion("AAPL", Action.BUY, 5, "500.00", "0.00", Level.NORMAL));
    }

    @Test
    void shouldSellATickerNotInTheAllocationWhenItsWeightIsWithinTheToleranceBand() {
        Market market = new Market().stock("AAPL", "100.00").stock("MSFT", "10.00");

        RebalanceReport report = calculate(Map.of("AAPL", 10L, "MSFT", 1L), weights("AAPL", "100"), market);

        // MSFT weighs 0.99% (within 5 points of 0) but the band does not apply to it; AAPL (99.01%) is within it.
        assertThat(report.investedValue()).isEqualTo(new BigDecimal("1010.00"));
        assertThat(report.suggestions()).containsExactly(
                suggestion("MSFT", Action.SELL, 1, "10.00", "0.00", Level.NORMAL));
    }

    @Test
    void shouldRoundBuysDownAndSellsUpWhenDifferencesAreNotWholeShares() {
        Market market = new Market().stock("AAPL", "100.00").stock("META", "100.00");

        // invested 2100.00; targets 1050.00 each: AAPL −150 → SELL 2 (1.5 up), META +150 → BUY 1 (1.5 down)
        RebalanceReport report = calculate(Map.of("AAPL", 12L, "META", 9L), weights("AAPL", "50", "META", "50"),
                market);

        assertThat(report.suggestions()).containsExactly(
                suggestion("AAPL", Action.SELL, 2, "200.00", "0.00", Level.NORMAL),
                suggestion("META", Action.BUY, 1, "100.00", "0.00", Level.NORMAL));
    }

    @Test
    void shouldOmitTheBuyWhenTheDifferenceIsBelowThePriceOfOneShare() {
        Market market = new Market().stock("AAPL", "100.00").stock("META", "100.00");

        // META's target is 60.00, less than one share at 100.00
        RebalanceReport report = calculate(Map.of("AAPL", 10L), weights("AAPL", "94", "META", "6"), market);

        assertThat(report.suggestions()).containsExactly(
                suggestion("AAPL", Action.SELL, 1, "100.00", "0.00", Level.NORMAL));
    }

    @Test
    void shouldPriceTheAmountAtTheCurrentPriceWhenThePriceIsNotRound() {
        Market market = new Market().stock("AAPL", "33.33").stock("META", "100.00");

        RebalanceReport report = calculate(Map.of("META", 10L), weights("AAPL", "100"), market);

        assertThat(report.suggestions()).containsExactly(
                suggestion("META", Action.SELL, 10, "1000.00", "0.00", Level.NORMAL),
                suggestion("AAPL", Action.BUY, 30, "999.90", "0.00", Level.NORMAL));
    }

    // --- tolerance band (step 4) ---

    @Test
    void shouldSuggestNothingWhenEachWeightIsExactlyFivePointsFromItsTarget() {
        Market market = new Market().stock("AAPL", "100.00").stock("META", "50.00");

        RebalanceReport report = calculate(Map.of("AAPL", 11L, "META", 18L), weights("AAPL", "50", "META", "50"),
                market);

        assertThat(report.investedValue()).isEqualTo(new BigDecimal("2000.00"));
        assertThat(report.suggestions()).isEmpty();
    }

    @Test
    void shouldSuggestWhenTheToleranceBandIsNarrowerThanTheDeviation() {
        Market market = new Market().stock("AAPL", "100.00").stock("META", "50.00");
        RebalanceThresholds narrow = new RebalanceThresholds(new BigDecimal("4.99"), new BigDecimal("7.00"),
                new BigDecimal("13.00"), new BigDecimal("20.00"));

        RebalanceReport report = calculator.calculate(PORTFOLIO_ID, Map.of("AAPL", 11L, "META", 18L),
                weights("AAPL", "50", "META", "50"), market.prices, market.lastCloses, narrow);

        assertThat(report.suggestions()).containsExactly(
                suggestion("AAPL", Action.SELL, 1, "100.00", "0.00", Level.NORMAL),
                suggestion("META", Action.BUY, 2, "100.00", "0.00", Level.NORMAL));
    }

    // --- price-drop levels (step 5) ---

    @ParameterizedTest
    @CsvSource({
            "93.00, 7.00, NORMAL",
            "92.99, 7.01, MODERATE",
            "87.00, 13.00, MODERATE",
            "86.99, 13.01, SEVERE",
            "80.00, 20.00, SEVERE",
            "79.99, 20.01, EXTREME"})
    void shouldClassifyTheDropInTheLowerLevelWhenItIsExactlyAtAThreshold(String price, String drop, Level level) {
        Market market = new Market().stock("AAPL", "100.00").stock("META", price, "100.00");

        RebalanceReport report = calculate(Map.of("AAPL", 10L), weights("AAPL", "50", "META", "50"), market);

        RebalanceSuggestion meta = suggestionFor(report, "META");
        assertThat(meta.dropPercent()).isEqualTo(new BigDecimal(drop));
        assertThat(meta.level()).isEqualTo(level);
    }

    @Test
    void shouldTurnTheSellIntoHoldAndKeepTheBuyWhenTheDropIsTenPercent() {
        Market market = new Market().stock("AAPL", "90.00", "100.00").stock("META", "90.00", "100.00");

        RebalanceReport report = calculate(Map.of("AAPL", 10L), weights("AAPL", "50", "META", "50"), market);

        assertThat(report.investedValue()).isEqualTo(new BigDecimal("900.00"));
        assertThat(report.suggestions()).containsExactly(
                suggestion("META", Action.BUY, 5, "450.00", "10.00", Level.MODERATE),
                suggestion("AAPL", Action.HOLD, 0, "0.00", "10.00", Level.MODERATE));
    }

    @Test
    void shouldTurnBothIntoHoldWhenTheDropIsFifteenPercent() {
        Market market = new Market().stock("AAPL", "85.00", "100.00").stock("META", "85.00", "100.00");

        RebalanceReport report = calculate(Map.of("AAPL", 10L), weights("AAPL", "50", "META", "50"), market);

        assertThat(report.suggestions()).containsExactly(
                suggestion("AAPL", Action.HOLD, 0, "0.00", "15.00", Level.SEVERE),
                suggestion("META", Action.HOLD, 0, "0.00", "15.00", Level.SEVERE));
    }

    @Test
    void shouldTurnBothIntoReviewWhenTheDropIsTwentyFivePercent() {
        Market market = new Market().stock("AAPL", "75.00", "100.00").stock("META", "75.00", "100.00");

        RebalanceReport report = calculate(Map.of("AAPL", 10L), weights("AAPL", "50", "META", "50"), market);

        assertThat(report.suggestions()).containsExactly(
                suggestion("AAPL", Action.REVIEW, 0, "0.00", "25.00", Level.EXTREME),
                suggestion("META", Action.REVIEW, 0, "0.00", "25.00", Level.EXTREME));
    }

    @Test
    void shouldCountADropOfZeroWhenThePriceRises() {
        Market market = new Market().stock("AAPL", "100.00").stock("META", "110.00", "100.00");

        RebalanceReport report = calculate(Map.of("AAPL", 10L), weights("AAPL", "50", "META", "50"), market);

        assertThat(suggestionFor(report, "META")).isEqualTo(
                suggestion("META", Action.BUY, 4, "440.00", "0.00", Level.NORMAL));
    }

    @Test
    void shouldHoldOrReviewATickerNotInTheAllocationAndKeepTheOthersWhenItsDropIsSevereOrExtreme() {
        Map<String, Long> holdings = Map.of("AAPL", 10L, "MSFT", 5L);
        Map<String, BigDecimal> allocation = weights("AAPL", "50", "META", "50");
        RebalanceReport normal = calculate(holdings, allocation,
                new Market().stock("AAPL", "100.00").stock("META", "100.00").stock("MSFT", "85.00", "85.00"));
        RebalanceReport severe = calculate(holdings, allocation,
                new Market().stock("AAPL", "100.00").stock("META", "100.00").stock("MSFT", "85.00", "100.00"));
        RebalanceReport extreme = calculate(holdings, allocation,
                new Market().stock("AAPL", "100.00").stock("META", "100.00").stock("MSFT", "85.00", "200.00"));

        assertThat(suggestionFor(normal, "MSFT")).isEqualTo(
                suggestion("MSFT", Action.SELL, 5, "425.00", "0.00", Level.NORMAL));
        assertThat(suggestionFor(severe, "MSFT")).isEqualTo(
                suggestion("MSFT", Action.HOLD, 0, "0.00", "15.00", Level.SEVERE));
        assertThat(suggestionFor(extreme, "MSFT").action()).isEqualTo(Action.REVIEW);
        assertThat(withoutTicker(severe, "MSFT")).isEqualTo(withoutTicker(normal, "MSFT"));
        assertThat(withoutTicker(extreme, "MSFT")).isEqualTo(withoutTicker(normal, "MSFT"));
    }

    // --- report (step 6) and edge cases ---

    @Test
    void shouldListSellsThenBuysThenHoldsThenReviewsEachByTickerWhenTheReportMixesActions() {
        Market market = new Market()
                .stock("AAPL", "100.00").stock("MSFT", "100.00").stock("AMZN", "85.00", "100.00")
                .stock("META", "100.00").stock("GOOGL", "100.00")
                .stock("TSLA", "75.00", "100.00").stock("NFLX", "85.00", "100.00");

        RebalanceReport report = calculate(Map.of("MSFT", 10L, "AAPL", 10L, "AMZN", 10L),
                weights("META", "25", "GOOGL", "25", "TSLA", "25", "NFLX", "25"), market);

        assertThat(report.suggestions()).extracting(RebalanceSuggestion::ticker, RebalanceSuggestion::action)
                .containsExactly(
                        tuple("AAPL", Action.SELL),
                        tuple("MSFT", Action.SELL),
                        tuple("GOOGL", Action.BUY),
                        tuple("META", Action.BUY),
                        tuple("AMZN", Action.HOLD),
                        tuple("NFLX", Action.HOLD),
                        tuple("TSLA", Action.REVIEW));
    }

    @Test
    void shouldReturnAnEmptyReportWithZeroInvestedWhenThePortfolioHoldsNothing() {
        Market market = new Market().stock("AAPL", "100.00").stock("META", "50.00");

        RebalanceReport report = calculate(Map.of(), weights("AAPL", "50", "META", "50"), market);

        assertThat(report.investedValue()).isEqualTo(new BigDecimal("0.00"));
        assertThat(report.suggestions()).isEmpty();
    }

    @Test
    void shouldRejectTheCalculationWhenALastCloseIsMissing() {
        Market market = new Market().stock("AAPL", "100.00");
        market.prices.put("META", new BigDecimal("50.00"));

        assertThatThrownBy(() -> calculate(Map.of("AAPL", 10L), weights("AAPL", "50", "META", "50"), market))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("META");
    }

    @Test
    void shouldRejectTheCalculationWhenACurrentPriceIsMissing() {
        Market market = new Market().stock("AAPL", "100.00");
        market.lastCloses.put("META", new BigDecimal("50.00"));

        assertThatThrownBy(() -> calculate(Map.of("AAPL", 10L), weights("AAPL", "50", "META", "50"), market))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("META");
    }

    @Test
    void shouldRejectThresholdsWhenTheLevelsAreNotAscendingOrNegative() {
        assertThatThrownBy(() -> new RebalanceThresholds(new BigDecimal("5"), new BigDecimal("13"),
                new BigDecimal("7"), new BigDecimal("20"))).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new RebalanceThresholds(new BigDecimal("-1"), new BigDecimal("7"),
                new BigDecimal("13"), new BigDecimal("20"))).isInstanceOf(IllegalArgumentException.class);
    }

    // --- helpers ---

    private RebalanceReport calculate(Map<String, Long> holdings, Map<String, BigDecimal> weights, Market market) {
        return calculator.calculate(PORTFOLIO_ID, holdings, weights, market.prices, market.lastCloses, DEFAULTS);
    }

    private static Map<String, BigDecimal> weights(String... tickersAndWeights) {
        Map<String, BigDecimal> weights = new LinkedHashMap<>();
        for (int i = 0; i < tickersAndWeights.length; i += 2) {
            weights.put(tickersAndWeights[i], new BigDecimal(tickersAndWeights[i + 1]));
        }
        return weights;
    }

    private static RebalanceSuggestion suggestion(String ticker, Action action, long quantity, String amount,
                                                  String drop, Level level) {
        return new RebalanceSuggestion(ticker, action, quantity, new BigDecimal(amount), new BigDecimal(drop), level);
    }

    private static RebalanceSuggestion suggestionFor(RebalanceReport report, String ticker) {
        return report.suggestions().stream().filter(s -> s.ticker().equals(ticker)).findFirst().orElseThrow();
    }

    private static List<RebalanceSuggestion> withoutTicker(RebalanceReport report, String ticker) {
        return report.suggestions().stream().filter(s -> !s.ticker().equals(ticker)).toList();
    }

    /** Current prices and last closes; a stock without an explicit last close closed at its current price. */
    private static final class Market {

        private final Map<String, BigDecimal> prices = new HashMap<>();
        private final Map<String, BigDecimal> lastCloses = new HashMap<>();

        Market stock(String ticker, String price) {
            return stock(ticker, price, price);
        }

        Market stock(String ticker, String price, String lastClose) {
            prices.put(ticker, new BigDecimal(price));
            lastCloses.put(ticker, new BigDecimal(lastClose));
            return this;
        }
    }
}
