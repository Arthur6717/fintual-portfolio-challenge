package com.challenge.fintual.marketdata.application.usecases;

import com.challenge.fintual.marketdata.application.ports.in.GetLastClosePricesQuery;
import com.challenge.fintual.marketdata.application.ports.in.LastClosePrices;
import com.challenge.fintual.marketdata.application.ports.out.LastClosePriceProvider;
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
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class GetLastClosePricesUseCaseTest {

    @Mock
    private LastClosePriceProvider provider;

    private GetLastClosePricesUseCase useCase() {
        return new GetLastClosePricesUseCase(new FixedStockCatalog("AAPL", "MSFT"), provider);
    }

    @Test
    void shouldReturnTheLastClosesWhenAllTickersAreKnown() {
        when(provider.lastCloses(Set.of("AAPL", "MSFT"))).thenReturn(Map.of("AAPL", new BigDecimal("100.00")));

        LastClosePrices closes = useCase().getLastClosePrices(new GetLastClosePricesQuery(Set.of("AAPL", "MSFT")));

        assertThat(closes.prices()).containsOnly(Map.entry("AAPL", new BigDecimal("100.00")));
    }

    @Test
    void shouldRejectTheRequestWhenATickerIsUnknown() {
        assertThatThrownBy(() -> useCase().getLastClosePrices(new GetLastClosePricesQuery(Set.of("AAPL", "ZZZZ"))))
                .isInstanceOf(UnknownStockException.class)
                .hasMessageContaining("ZZZZ");
        verifyNoInteractions(provider);
    }

    @Test
    void shouldTreatGovtAsUnknownWhenItIsRequested() {
        assertThatThrownBy(() -> useCase().getLastClosePrices(new GetLastClosePricesQuery(Set.of("GOVT"))))
                .isInstanceOf(UnknownStockException.class);
        verifyNoInteractions(provider);
    }

    @Test
    void shouldReturnNoClosesWhenNoTickerIsRequested() {
        assertThat(useCase().getLastClosePrices(new GetLastClosePricesQuery(Set.of())).prices()).isEmpty();
        verifyNoInteractions(provider);
    }
}
