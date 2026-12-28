package com.challenge.fintual.marketdata.application.usecases;

import com.challenge.fintual.marketdata.application.ports.in.FindStocksQuery;
import com.challenge.fintual.marketdata.application.ports.in.FoundStocks;
import com.challenge.fintual.marketdata.testsupport.FixedStockCatalog;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/** The catalog check other contexts use before an allocation or an order; it never throws (contracts/ports.md). */
class FindStocksUseCaseTest {

    private final FindStocksUseCase useCase = new FindStocksUseCase(new FixedStockCatalog("AAPL", "MSFT"));

    @Test
    void shouldSplitTickersIntoKnownAndUnknownWhenSomeAreOutsideTheCatalog() {
        FoundStocks found = useCase.findStocks(new FindStocksQuery(Set.of("AAPL", "MSFT", "ZZZZ")));

        assertThat(found.known()).containsExactlyInAnyOrder("AAPL", "MSFT");
        assertThat(found.unknown()).containsExactly("ZZZZ");
    }

    @Test
    void shouldReportGovtAsUnknownWhenItIsLookedUp() {
        FoundStocks found = useCase.findStocks(new FindStocksQuery(Set.of("GOVT", "AAPL")));

        assertThat(found.known()).containsExactly("AAPL");
        assertThat(found.unknown()).containsExactly("GOVT");
    }

    @Test
    void shouldFindNothingWhenNoTickerIsGiven() {
        FoundStocks found = useCase.findStocks(new FindStocksQuery(Set.of()));

        assertThat(found.known()).isEmpty();
        assertThat(found.unknown()).isEmpty();
    }
}
