package com.challenge.fintual.marketdata.application.usecases;

import com.challenge.fintual.marketdata.application.ports.in.Availability;
import com.challenge.fintual.marketdata.application.ports.in.GetStockAvailabilityQuery;
import com.challenge.fintual.marketdata.application.ports.in.StockAvailabilities;
import com.challenge.fintual.marketdata.application.ports.out.StockAvailabilityRepository;
import com.challenge.fintual.marketdata.domain.StockAvailability;
import com.challenge.fintual.marketdata.domain.exceptions.UnknownStockException;
import com.challenge.fintual.marketdata.testsupport.FixedStockCatalog;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class GetStockAvailabilityUseCaseTest {

    @Mock
    private StockAvailabilityRepository repository;

    private GetStockAvailabilityUseCase useCase() {
        return new GetStockAvailabilityUseCase(new FixedStockCatalog("AAPL", "MSFT"), repository);
    }

    @Test
    void shouldReturnAvailableAndMaximumUnitsWhenTickersAreKnown() {
        StockAvailability aapl = StockAvailability.full("AAPL", 100);
        aapl.reserveAllOrNothing(30);
        when(repository.findByTicker("AAPL")).thenReturn(Optional.of(aapl));
        when(repository.findByTicker("MSFT")).thenReturn(Optional.of(StockAvailability.full("MSFT", 100)));

        StockAvailabilities result = useCase().getStockAvailability(new GetStockAvailabilityQuery(Set.of("AAPL", "MSFT")));

        assertThat(result.items()).containsOnly(
                Map.entry("AAPL", new Availability(70, 100)),
                Map.entry("MSFT", new Availability(100, 100)));
    }

    @Test
    void shouldRejectTheQueryWhenATickerIsUnknown() {
        assertThatThrownBy(() -> useCase().getStockAvailability(new GetStockAvailabilityQuery(Set.of("AAPL", "ZZZZ"))))
                .isInstanceOf(UnknownStockException.class);
        verifyNoInteractions(repository);
    }

    @Test
    void shouldTreatGovtAsUnknownWhenQueried() {
        assertThatThrownBy(() -> useCase().getStockAvailability(new GetStockAvailabilityQuery(Set.of("GOVT"))))
                .isInstanceOf(UnknownStockException.class);
        verifyNoInteractions(repository);
    }

    @Test
    void shouldFailWhenAKnownTickerHasNoAvailabilityRecord() {
        when(repository.findByTicker("AAPL")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> useCase().getStockAvailability(new GetStockAvailabilityQuery(Set.of("AAPL"))))
                .isInstanceOf(IllegalStateException.class);
    }
}
