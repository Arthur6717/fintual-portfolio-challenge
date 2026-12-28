package com.challenge.fintual.marketdata.application.usecases;

import com.challenge.fintual.marketdata.application.ports.in.ReserveUnitsCommand;
import com.challenge.fintual.marketdata.application.ports.in.ReserveUnitsCommand.Mode;
import com.challenge.fintual.marketdata.application.ports.in.ReservedUnits;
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
class ReserveUnitsUseCaseTest {

    @Mock
    private StockAvailabilityRepository repository;

    private final StockAvailability aapl = StockAvailability.full("AAPL", 10);

    private ReserveUnitsUseCase useCase() {
        return new ReserveUnitsUseCase(new FixedStockCatalog("AAPL"), repository);
    }

    @Test
    void shouldReserveTheWholeQuantityWhenAllOrNothingHasEnoughUnits() {
        applyChangesTo(aapl);

        ReservedUnits reserved = useCase().reserveUnits(new ReserveUnitsCommand("AAPL", 10, Mode.ALL_OR_NOTHING));

        assertThat(reserved).isEqualTo(new ReservedUnits("AAPL", 10));
        assertThat(aapl.availableUnits()).isZero();
    }

    @Test
    void shouldReserveNothingWhenAllOrNothingIsShortOfUnits() {
        applyChangesTo(aapl);

        ReservedUnits reserved = useCase().reserveUnits(new ReserveUnitsCommand("AAPL", 11, Mode.ALL_OR_NOTHING));

        assertThat(reserved.quantity()).isZero();
        assertThat(aapl.availableUnits()).isEqualTo(10);
    }

    @Test
    void shouldReserveWhatIsAvailableWhenUpToExceedsTheUnits() {
        applyChangesTo(aapl);

        ReservedUnits reserved = useCase().reserveUnits(new ReserveUnitsCommand("AAPL", 15, Mode.UP_TO));

        assertThat(reserved).isEqualTo(new ReservedUnits("AAPL", 10));
        assertThat(aapl.availableUnits()).isZero();
    }

    @Test
    void shouldRejectTheReservationWhenTheTickerIsUnknown() {
        assertThatThrownBy(() -> useCase().reserveUnits(new ReserveUnitsCommand("ZZZZ", 1, Mode.UP_TO)))
                .isInstanceOf(UnknownStockException.class);
        verifyNoInteractions(repository);
    }

    @Test
    void shouldTreatGovtAsUnknownWhenReserving() {
        assertThatThrownBy(() -> useCase().reserveUnits(new ReserveUnitsCommand("GOVT", 1, Mode.ALL_OR_NOTHING)))
                .isInstanceOf(UnknownStockException.class);
        verifyNoInteractions(repository);
    }

    @Test
    void shouldRejectTheCommandWhenTheQuantityIsNotPositive() {
        assertThatThrownBy(() -> new ReserveUnitsCommand("AAPL", 0, Mode.UP_TO)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new ReserveUnitsCommand("AAPL", 1, null)).isInstanceOf(NullPointerException.class);
    }

    @SuppressWarnings("unchecked")
    private void applyChangesTo(StockAvailability stock) {
        when(repository.update(eq(stock.ticker()), any()))
                .thenAnswer(invocation -> ((Function<StockAvailability, Object>) invocation.getArgument(1)).apply(stock));
    }
}
