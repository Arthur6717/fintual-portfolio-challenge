package com.challenge.fintual.marketdata.application.usecases;

import com.challenge.fintual.marketdata.application.ports.in.CurrentPrices;
import com.challenge.fintual.marketdata.application.ports.in.GetCurrentPricesQuery;
import com.challenge.fintual.marketdata.application.ports.out.CurrentPriceProvider;
import com.challenge.fintual.marketdata.domain.exceptions.PriceUnavailableException;
import com.challenge.fintual.marketdata.domain.exceptions.UnknownStockException;
import com.challenge.fintual.marketdata.testsupport.FixedStockCatalog;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class GetCurrentPricesUseCaseTest {

    @Mock
    private CurrentPriceProvider provider;

    private GetCurrentPricesUseCase useCase() {
        return new GetCurrentPricesUseCase(new FixedStockCatalog("AAPL", "META", "MSFT"), provider);
    }

    @Test
    void shouldReturnOnePricePerTickerWhenAllAreKnown() {
        when(provider.currentPrices(Set.of("AAPL", "META")))
                .thenReturn(Map.of("AAPL", new BigDecimal("110.00"), "META", new BigDecimal("80.00")));

        CurrentPrices prices = useCase().getCurrentPrices(new GetCurrentPricesQuery(Set.of("AAPL", "META")));

        assertThat(prices.prices()).containsOnly(
                Map.entry("AAPL", new BigDecimal("110.00")), Map.entry("META", new BigDecimal("80.00")));
    }

    @Test
    void shouldRejectTheWholeRequestWhenATickerIsUnknown() {
        assertThatThrownBy(() -> useCase().getCurrentPrices(new GetCurrentPricesQuery(Set.of("AAPL", "ZZZZ"))))
                .isInstanceOf(UnknownStockException.class)
                .satisfies(e -> assertThat(((UnknownStockException) e).tickers()).containsExactly("ZZZZ"));
        verifyNoInteractions(provider);
    }

    @Test
    void shouldTreatGovtAsUnknownWhenItIsRequested() {
        assertThatThrownBy(() -> useCase().getCurrentPrices(new GetCurrentPricesQuery(Set.of("GOVT"))))
                .isInstanceOf(UnknownStockException.class)
                .hasMessageContaining("GOVT");
        verify(provider, never()).currentPrices(any());
    }

    @Test
    void shouldPropagateTheRejectionWhenAPriceIsUnavailable() {
        when(provider.currentPrices(Set.of("AAPL"))).thenThrow(new PriceUnavailableException(Set.of("AAPL")));

        assertThatThrownBy(() -> useCase().getCurrentPrices(new GetCurrentPricesQuery(Set.of("AAPL"))))
                .isInstanceOf(PriceUnavailableException.class);
    }

    @Test
    void shouldReturnNoPricesWithoutCallingTheProviderWhenNoTickerIsRequested() {
        assertThat(useCase().getCurrentPrices(new GetCurrentPricesQuery(Set.of())).prices()).isEmpty();
        verifyNoInteractions(provider);
    }
}
