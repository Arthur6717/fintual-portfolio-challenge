package com.challenge.fintual.marketdata.application.usecases;

import com.challenge.fintual.marketdata.application.ports.in.ReserveUnitsCommand;
import com.challenge.fintual.marketdata.application.ports.in.ReserveUnitsPort;
import com.challenge.fintual.marketdata.application.ports.in.ReservedUnits;
import com.challenge.fintual.marketdata.application.ports.out.StockAvailabilityRepository;
import com.challenge.fintual.marketdata.application.ports.out.StockCatalogRepository;
import com.challenge.fintual.marketdata.domain.exceptions.UnknownStockException;
import com.challenge.fintual.shared.domain.annotations.UseCase;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Set;

/**
 * Reserves units of a stock (FR-010), all or nothing or up to what is available (the market side of
 * FILL_OR_KILL and IMMEDIATE_OR_CANCEL, FR-004). The check and the change happen in one atomic per-ticker update,
 * so concurrent reservations never exceed the available units (NFR-003; research R7).
 */
@UseCase
public class ReserveUnitsUseCase implements ReserveUnitsPort {

    private static final Logger LOGGER = LoggerFactory.getLogger(ReserveUnitsUseCase.class);

    private final StockCatalogRepository catalog;
    private final StockAvailabilityRepository availability;

    public ReserveUnitsUseCase(StockCatalogRepository catalog, StockAvailabilityRepository availability) {
        this.catalog = catalog;
        this.availability = availability;
    }

    @Override
    public ReservedUnits reserveUnits(ReserveUnitsCommand command) {
        Set<String> unknown = catalog.unknownOf(Set.of(command.ticker()));
        if (!unknown.isEmpty()) {
            LOGGER.info("Units reservation rejected: unknown stock, ticker={}, quantity={}",
                    command.ticker(), command.quantity());
            throw new UnknownStockException(unknown);
        }
        long reserved = availability.update(command.ticker(), stock -> switch (command.mode()) {
            case ALL_OR_NOTHING -> stock.reserveAllOrNothing(command.quantity());
            case UP_TO -> stock.reserveUpTo(command.quantity());
        });
        LOGGER.info("Units reserved: ticker={}, requested={}, reserved={}, mode={}",
                command.ticker(), command.quantity(), reserved, command.mode());
        return new ReservedUnits(command.ticker(), reserved);
    }
}
