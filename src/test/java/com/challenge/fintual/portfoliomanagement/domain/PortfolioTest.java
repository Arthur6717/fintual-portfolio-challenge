package com.challenge.fintual.portfoliomanagement.domain;

import com.challenge.fintual.portfoliomanagement.domain.exceptions.InsufficientHoldingsException;
import com.challenge.fintual.portfoliomanagement.domain.exceptions.InvalidOrderException;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** FR-003: holdings grow with buys and shrink with sells, never below 0 and never at 0. */
class PortfolioTest {

    private final Portfolio portfolio = Portfolio.create(UUID.randomUUID());

    @Test
    void shouldCreateAHoldingWhenAddingStocksNotHeldYet() {
        portfolio.addStocks("AAPL", 5);

        assertThat(portfolio.holdings()).singleElement().satisfies(holding -> {
            assertThat(holding.ticker()).isEqualTo("AAPL");
            assertThat(holding.quantity()).isEqualTo(5);
        });
        assertThat(portfolio.quantityOf("AAPL")).isEqualTo(5);
    }

    @Test
    void shouldIncreaseTheHoldingAndKeepItsIdWhenAddingStocksAlreadyHeld() {
        portfolio.addStocks("AAPL", 5);
        UUID holdingId = portfolio.holdings().getFirst().id();

        portfolio.addStocks("AAPL", 3);

        assertThat(portfolio.holdings()).singleElement().satisfies(holding -> {
            assertThat(holding.id()).isEqualTo(holdingId);
            assertThat(holding.quantity()).isEqualTo(8);
        });
    }

    @Test
    void shouldKeepHoldingsSortedByTickerWhenAddingSeveralStocks() {
        portfolio.addStocks("MSFT", 1);
        portfolio.addStocks("AAPL", 1);

        assertThat(portfolio.holdings()).extracting(Holding::ticker).containsExactly("AAPL", "MSFT");
    }

    @Test
    void shouldDecreaseTheHoldingWhenRemovingPartOfIt() {
        portfolio.addStocks("AAPL", 5);

        portfolio.removeStocks("AAPL", 2);

        assertThat(portfolio.quantityOf("AAPL")).isEqualTo(3);
    }

    @Test
    void shouldRemoveTheHoldingWhenItReachesZero() {
        portfolio.addStocks("AAPL", 5);

        portfolio.removeStocks("AAPL", 5);

        assertThat(portfolio.holdings()).isEmpty();
        assertThat(portfolio.quantityOf("AAPL")).isZero();
    }

    @Test
    void shouldRejectTheRemovalAndChangeNothingWhenItExceedsTheHolding() {
        portfolio.addStocks("AAPL", 5);

        assertThatThrownBy(() -> portfolio.removeStocks("AAPL", 6))
                .isInstanceOf(InsufficientHoldingsException.class)
                .hasMessageContaining("AAPL");
        assertThat(portfolio.quantityOf("AAPL")).isEqualTo(5);
    }

    @Test
    void shouldRejectTheRemovalWhenTheTickerIsNotHeld() {
        assertThatThrownBy(() -> portfolio.removeStocks("MSFT", 1))
                .isInstanceOf(InsufficientHoldingsException.class)
                .hasMessageContaining("MSFT");
    }

    @Test
    void shouldRejectTheRemovalLaterWhenTheWholePositionWasSold() {
        portfolio.addStocks("AAPL", 5);
        portfolio.removeStocks("AAPL", 5);

        assertThatThrownBy(() -> portfolio.removeStocks("AAPL", 1))
                .isInstanceOf(InsufficientHoldingsException.class);
    }

    @Test
    void shouldRejectAddingStocksWhenTheQuantityIsNotPositive() {
        assertThatThrownBy(() -> portfolio.addStocks("AAPL", 0)).isInstanceOf(InvalidOrderException.class);
        assertThatThrownBy(() -> portfolio.addStocks("AAPL", -1)).isInstanceOf(InvalidOrderException.class);
        assertThat(portfolio.holdings()).isEmpty();
    }

    @Test
    void shouldRejectRemovingStocksWhenTheQuantityIsNotPositive() {
        portfolio.addStocks("AAPL", 5);

        assertThatThrownBy(() -> portfolio.removeStocks("AAPL", 0)).isInstanceOf(InvalidOrderException.class);
        assertThatThrownBy(() -> portfolio.removeStocks("AAPL", -2)).isInstanceOf(InvalidOrderException.class);
        assertThat(portfolio.quantityOf("AAPL")).isEqualTo(5);
    }

    @Test
    void shouldPassTheHoldingCheckWhenEnoughSharesAreHeld() {
        portfolio.addStocks("AAPL", 5);

        portfolio.requireHeld("AAPL", 5);

        assertThatThrownBy(() -> portfolio.requireHeld("AAPL", 6))
                .isInstanceOf(InsufficientHoldingsException.class);
    }

    @Test
    void shouldNotShareHoldingsWithItsCopyWhenTheCopyChanges() {
        portfolio.addStocks("AAPL", 5);
        Portfolio copy = portfolio.copy();

        copy.addStocks("AAPL", 1);
        copy.addStocks("MSFT", 1);

        assertThat(portfolio.quantityOf("AAPL")).isEqualTo(5);
        assertThat(portfolio.quantityOf("MSFT")).isZero();
        assertThat(copy.id()).isEqualTo(portfolio.id());
    }
}
