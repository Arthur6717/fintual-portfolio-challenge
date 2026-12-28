package com.challenge.fintual.marketdata.application.usecases;

import com.challenge.fintual.marketdata.application.ports.in.ListStocksQuery;
import com.challenge.fintual.marketdata.application.ports.in.StockList;
import com.challenge.fintual.marketdata.testsupport.FixedStockCatalog;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ListStocksUseCaseTest {

    @Test
    void shouldListTheCatalogSortedAndWithoutGovtWhenAsked() {
        ListStocksUseCase useCase = new ListStocksUseCase(new FixedStockCatalog("MSFT", "AAPL", "NVDA"));

        StockList list = useCase.listStocks(new ListStocksQuery());

        assertThat(list.tickers()).containsExactly("AAPL", "MSFT", "NVDA").doesNotContain("GOVT");
    }

    @Test
    void shouldReturnAnImmutableListWhenListing() {
        StockList list = new ListStocksUseCase(new FixedStockCatalog("AAPL")).listStocks(new ListStocksQuery());

        assertThatThrownBy(() -> list.tickers().add("GOVT")).isInstanceOf(UnsupportedOperationException.class);
    }
}
