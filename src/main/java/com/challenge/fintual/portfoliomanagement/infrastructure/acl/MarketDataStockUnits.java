package com.challenge.fintual.portfoliomanagement.infrastructure.acl;

import com.challenge.fintual.marketdata.application.ports.in.GetStockAvailabilityPort;
import com.challenge.fintual.marketdata.application.ports.in.GetStockAvailabilityQuery;
import com.challenge.fintual.marketdata.application.ports.in.ReserveUnitsCommand;
import com.challenge.fintual.marketdata.application.ports.in.ReserveUnitsPort;
import com.challenge.fintual.marketdata.application.ports.in.ReturnUnitsCommand;
import com.challenge.fintual.marketdata.application.ports.in.ReturnUnitsPort;
import com.challenge.fintual.portfoliomanagement.application.ports.out.StockUnits;
import org.springframework.stereotype.Component;

import java.util.Set;

/**
 * {@link StockUnits} over Market Data's availability ports (FR-010). Market Data changes units atomically per
 * ticker and never learns who reserves them (FR-008).
 *
 * <p>Tickers reach it already checked through {@code StockCatalog}, so Market Data's unknown-stock rejection
 * does not arise here.
 */
@Component
public class MarketDataStockUnits implements StockUnits {

    private final GetStockAvailabilityPort getStockAvailability;
    private final ReserveUnitsPort reserveUnits;
    private final ReturnUnitsPort returnUnits;

    public MarketDataStockUnits(GetStockAvailabilityPort getStockAvailability, ReserveUnitsPort reserveUnits,
                                ReturnUnitsPort returnUnits) {
        this.getStockAvailability = getStockAvailability;
        this.reserveUnits = reserveUnits;
        this.returnUnits = returnUnits;
    }

    @Override
    public long available(String ticker) {
        return getStockAvailability.getStockAvailability(new GetStockAvailabilityQuery(Set.of(ticker)))
                .items().get(ticker).available();
    }

    @Override
    public long reserve(String ticker, long quantity, ReservationMode mode) {
        ReserveUnitsCommand.Mode marketMode = switch (mode) {
            case ALL_OR_NOTHING -> ReserveUnitsCommand.Mode.ALL_OR_NOTHING;
            case UP_TO -> ReserveUnitsCommand.Mode.UP_TO;
        };
        return reserveUnits.reserveUnits(new ReserveUnitsCommand(ticker, quantity, marketMode)).quantity();
    }

    @Override
    public void returnUnits(String ticker, long quantity) {
        returnUnits.returnUnits(new ReturnUnitsCommand(ticker, quantity));
    }
}
