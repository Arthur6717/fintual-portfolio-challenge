package com.challenge.fintual.marketdata.application.usecases;

import com.challenge.fintual.marketdata.application.ports.in.ReturnUnitsCommand;
import com.challenge.fintual.marketdata.application.ports.out.StockAvailabilityRepository;
import com.challenge.fintual.marketdata.domain.StockAvailability;
import com.challenge.fintual.marketdata.domain.exceptions.UnknownStockException;
import com.challenge.fintual.marketdata.testsupport.FixedStockCatalog;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.function.Function;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ReturnUnitsUseCaseTest {

    @Mock
    private StockAvailabilityRepository repository;

    private ReturnUnitsUseCase useCase() {
        return new ReturnUnitsUseCase(new FixedStockCatalog("AAPL"), repository);
    }

    @Test
    void shouldAddTheUnitsBackWhenTheyWereReserved() {
        StockAvailability aapl = StockAvailability.full("AAPL", 10);
        aapl.reserveAllOrNothing(4);
        applyChangesTo(aapl);

        useCase().returnUnits(new ReturnUnitsCommand("AAPL", 4));

        assertThat(aapl.availableUnits()).isEqualTo(10);
    }

    @Test
    void shouldFailWhenReturningMoreThanWasReserved() {
        StockAvailability aapl = StockAvailability.full("AAPL", 10);
        applyChangesTo(aapl);

        assertThatThrownBy(() -> useCase().returnUnits(new ReturnUnitsCommand("AAPL", 1)))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void shouldRejectTheReturnWhenTheTickerIsUnknown() {
        assertThatThrownBy(() -> useCase().returnUnits(new ReturnUnitsCommand("ZZZZ", 1)))
                .isInstanceOf(UnknownStockException.class);
        verifyNoInteractions(repository);
    }

    @Test
    void shouldTreatGovtAsUnknownWhenReturning() {
        assertThatThrownBy(() -> useCase().returnUnits(new ReturnUnitsCommand("GOVT", 1)))
                .isInstanceOf(UnknownStockException.class);
        verifyNoInteractions(repository);
    }

    @Test
    void shouldRejectTheCommandWhenTheQuantityIsNotPositive() {
        assertThatThrownBy(() -> new ReturnUnitsCommand("AAPL", -1)).isInstanceOf(IllegalArgumentException.class);
    }

    @SuppressWarnings("unchecked")
    private void applyChangesTo(StockAvailability stock) {
        when(repository.update(eq(stock.ticker()), any()))
                .thenAnswer(invocation -> ((Function<StockAvailability, Object>) invocation.getArgument(1)).apply(stock));
    }
}
