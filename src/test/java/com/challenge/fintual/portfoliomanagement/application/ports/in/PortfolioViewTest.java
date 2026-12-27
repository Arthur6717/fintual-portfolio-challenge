package com.challenge.fintual.portfoliomanagement.application.ports.in;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** FR-003: the portfolio view lists its holdings sorted by ticker, whatever order they arrive in. */
class PortfolioViewTest {

    @Test
    void shouldSortTheHoldingsByTickerWhenBuilt() {
        List<HoldingView> unsorted = new ArrayList<>(List.of(
                new HoldingView("MSFT", 2), new HoldingView("AAPL", 5), new HoldingView("META", 1)));

        PortfolioView view = new PortfolioView(UUID.randomUUID(), UUID.randomUUID(), unsorted, BigDecimal.ONE);

        assertThat(view.holdings()).extracting(HoldingView::ticker).containsExactly("AAPL", "META", "MSFT");
    }

    @Test
    void shouldKeepTheViewUnchangedWhenTheSourceListChanges() {
        List<HoldingView> holdings = new ArrayList<>(List.of(new HoldingView("AAPL", 5)));
        PortfolioView view = new PortfolioView(UUID.randomUUID(), UUID.randomUUID(), holdings, BigDecimal.ONE);

        holdings.add(new HoldingView("MSFT", 1));

        assertThat(view.holdings()).hasSize(1);
        assertThatThrownBy(() -> view.holdings().add(new HoldingView("META", 1)))
                .isInstanceOf(UnsupportedOperationException.class);
    }
}
