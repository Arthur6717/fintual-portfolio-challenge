package com.challenge.fintual.marketdata.domain;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class StockAvailabilityTest {

    @Test
    void shouldStartWithEveryUnitAvailableWhenCreatedFull() {
        StockAvailability availability = StockAvailability.full("AAPL", 100);

        assertThat(availability.ticker()).isEqualTo("AAPL");
        assertThat(availability.maxUnits()).isEqualTo(100);
        assertThat(availability.availableUnits()).isEqualTo(100);
        assertThat(availability.id()).isNotNull();
    }

    @Test
    void shouldReserveTheWholeQuantityWhenAllOrNothingHasEnoughUnits() {
        StockAvailability availability = StockAvailability.full("AAPL", 100);

        assertThat(availability.reserveAllOrNothing(100)).isEqualTo(100);
        assertThat(availability.availableUnits()).isZero();
    }

    @Test
    void shouldReserveNothingWhenAllOrNothingIsShortOfUnits() {
        StockAvailability availability = StockAvailability.full("AAPL", 100);
        availability.reserveAllOrNothing(98);

        assertThat(availability.reserveAllOrNothing(3)).isZero();
        assertThat(availability.availableUnits()).isEqualTo(2);
    }

    @Test
    void shouldReserveOnlyWhatIsAvailableWhenUpToExceedsTheUnits() {
        StockAvailability availability = StockAvailability.full("AAPL", 100);
        availability.reserveAllOrNothing(97);

        assertThat(availability.reserveUpTo(5)).isEqualTo(3);
        assertThat(availability.availableUnits()).isZero();
    }

    @Test
    void shouldReserveTheWholeQuantityWhenUpToHasEnoughUnits() {
        StockAvailability availability = StockAvailability.full("AAPL", 100);

        assertThat(availability.reserveUpTo(5)).isEqualTo(5);
        assertThat(availability.availableUnits()).isEqualTo(95);
    }

    @Test
    void shouldReserveNothingWhenUpToFindsNoUnits() {
        StockAvailability availability = StockAvailability.full("AAPL", 10);
        availability.reserveAllOrNothing(10);

        assertThat(availability.reserveUpTo(5)).isZero();
        assertThat(availability.availableUnits()).isZero();
    }

    @Test
    void shouldReleaseUnitsUpToTheMaximumWhenReturned() {
        StockAvailability availability = StockAvailability.full("AAPL", 100);
        availability.reserveAllOrNothing(40);

        availability.release(40);

        assertThat(availability.availableUnits()).isEqualTo(100);
    }

    @Test
    void shouldRejectReleaseWhenItWouldExceedTheMaximum() {
        StockAvailability availability = StockAvailability.full("AAPL", 100);
        availability.reserveAllOrNothing(10);

        assertThatThrownBy(() -> availability.release(11)).isInstanceOf(IllegalStateException.class);
        assertThat(availability.availableUnits()).isEqualTo(90);
    }

    @ParameterizedTest
    @ValueSource(longs = {0, -1})
    void shouldRejectQuantityWhenItIsNotPositive(long quantity) {
        StockAvailability availability = StockAvailability.full("AAPL", 100);

        assertThatThrownBy(() -> availability.reserveAllOrNothing(quantity)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> availability.reserveUpTo(quantity)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> availability.release(quantity)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void shouldRejectCreationWhenMaximumIsNotPositive() {
        assertThatThrownBy(() -> StockAvailability.full("AAPL", 0)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void shouldKeepTheOriginalUnchangedWhenTheCopyChanges() {
        StockAvailability original = StockAvailability.full("AAPL", 100);
        StockAvailability copy = original.copy();

        copy.reserveAllOrNothing(30);

        assertThat(original.availableUnits()).isEqualTo(100);
        assertThat(copy.availableUnits()).isEqualTo(70);
        assertThat(copy.id()).isEqualTo(original.id());
    }
}
