package com.challenge.fintual.portfoliomanagement.domain;

import com.challenge.fintual.portfoliomanagement.domain.TargetAllocation.Weight;
import com.challenge.fintual.portfoliomanagement.domain.exceptions.AllocationNotDefinedException;
import com.challenge.fintual.portfoliomanagement.domain.exceptions.InvalidAllocationException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * FR-011, FR-007: an allocation is non-empty, each weight is greater than 0 with at most 2 decimals, the
 * weights add up to exactly 100.00, {@code GOVT} is never part of it and no ticker appears twice.
 */
class TargetAllocationTest {

    @Test
    void shouldAcceptTheAllocationWhenWeightsAddUpToHundred() {
        TargetAllocation allocation = TargetAllocation.of(List.of(weight("META", "40"), weight("AAPL", "60.00")));

        assertThat(allocation.id()).isNotNull();
        assertThat(allocation.weights()).containsExactly(
                Map.entry("META", new BigDecimal("40.00")),
                Map.entry("AAPL", new BigDecimal("60.00")));
        assertThat(allocation.tickers()).containsExactly("META", "AAPL");
    }

    @Test
    void shouldAcceptTheAllocationWhenItHasASingleTickerAtHundred() {
        assertThat(TargetAllocation.of(List.of(weight("AAPL", "100.00"))).weights()).hasSize(1);
    }

    @ParameterizedTest
    @ValueSource(strings = {"59.99", "60.01"})
    void shouldRejectTheAllocationWhenWeightsDoNotAddUpToHundred(String aaplWeight) {
        assertThatThrownBy(() -> TargetAllocation.of(List.of(weight("META", "40.00"), weight("AAPL", aaplWeight))))
                .isInstanceOf(InvalidAllocationException.class)
                .hasMessageContaining("100");
    }

    @ParameterizedTest
    @ValueSource(strings = {"0", "0.00", "-10.00"})
    void shouldRejectTheAllocationWhenAWeightIsNotPositive(String metaWeight) {
        assertThatThrownBy(() -> TargetAllocation.of(List.of(weight("META", metaWeight), weight("AAPL", "100.00"))))
                .isInstanceOf(InvalidAllocationException.class);
    }

    @Test
    void shouldRejectTheAllocationWhenAWeightHasMoreThanTwoDecimals() {
        assertThatThrownBy(() -> TargetAllocation.of(List.of(weight("META", "40.005"), weight("AAPL", "59.995"))))
                .isInstanceOf(InvalidAllocationException.class)
                .hasMessageContaining("decimals");
    }

    @Test
    void shouldRejectTheAllocationWhenItIncludesGovt() {
        assertThatThrownBy(() -> TargetAllocation.of(List.of(weight("GOVT", "40.00"), weight("AAPL", "60.00"))))
                .isInstanceOf(InvalidAllocationException.class)
                .hasMessageContaining("GOVT");
    }

    @Test
    void shouldRejectTheAllocationWhenATickerAppearsTwice() {
        assertThatThrownBy(() -> TargetAllocation.of(List.of(weight("AAPL", "40.00"), weight("AAPL", "60.00"))))
                .isInstanceOf(InvalidAllocationException.class)
                .hasMessageContaining("AAPL");
    }

    @Test
    void shouldRejectTheAllocationWhenItIsEmpty() {
        assertThatThrownBy(() -> TargetAllocation.of(List.of())).isInstanceOf(InvalidAllocationException.class);
    }

    @Test
    void shouldRejectTheAllocationWhenATickerIsBlankOrAWeightIsMissing() {
        assertThatThrownBy(() -> TargetAllocation.of(List.of(weight(" ", "100.00"))))
                .isInstanceOf(InvalidAllocationException.class);
        assertThatThrownBy(() -> TargetAllocation.of(List.of(new Weight("AAPL", null))))
                .isInstanceOf(InvalidAllocationException.class);
    }

    @Test
    void shouldReplaceTheAllocationAsAWholeWhenAPortfolioGetsANewOne() {
        Portfolio portfolio = Portfolio.create(UUID.randomUUID());
        portfolio.replaceAllocation(TargetAllocation.of(List.of(weight("META", "40"), weight("AAPL", "60"))));

        portfolio.replaceAllocation(TargetAllocation.of(List.of(weight("MSFT", "100"))));

        assertThat(portfolio.requireAllocation().tickers()).containsExactly("MSFT");
        assertThat(portfolio.copy().requireAllocation().tickers()).containsExactly("MSFT");
    }

    @Test
    void shouldRejectTheRequestForAnAllocationWhenThePortfolioHasNone() {
        Portfolio portfolio = Portfolio.create(UUID.randomUUID());

        assertThat(portfolio.targetAllocation()).isEmpty();
        assertThatThrownBy(portfolio::requireAllocation)
                .isInstanceOf(AllocationNotDefinedException.class)
                .hasMessageContaining(portfolio.id().toString());
    }

    private static Weight weight(String ticker, String value) {
        return new Weight(ticker, new BigDecimal(value));
    }
}
