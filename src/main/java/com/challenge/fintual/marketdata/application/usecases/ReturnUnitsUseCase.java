package com.challenge.fintual.marketdata.application.usecases;

import com.challenge.fintual.marketdata.application.ports.in.ReturnUnitsCommand;
import com.challenge.fintual.marketdata.application.ports.in.ReturnUnitsPort;
import com.challenge.fintual.marketdata.application.ports.out.StockAvailabilityRepository;
import com.challenge.fintual.marketdata.application.ports.out.StockCatalogRepository;
import com.challenge.fintual.marketdata.domain.exceptions.UnknownStockException;
import com.challenge.fintual.shared.domain.annotations.UseCase;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Set;

/**
 * Puts the units of an executed sell back in the market (FR-010), atomically per ticker (NFR-003). The
 * available units never exceed the configured maximum.
 */
@UseCase
public class ReturnUnitsUseCase implements ReturnUnitsPort {

    private static final Logger LOGGER = LoggerFactory.getLogger(ReturnUnitsUseCase.class);

    private final StockCatalogRepository catalog;
    private final StockAvailabilityRepository availability;

    public ReturnUnitsUseCase(StockCatalogRepository catalog, StockAvailabilityRepository availability) {
        this.catalog = catalog;
        this.availability = availability;
    }

    @Override
    public void returnUnits(ReturnUnitsCommand command) {
        Set<String> unknown = catalog.unknownOf(Set.of(command.ticker()));
        if (!unknown.isEmpty()) {
            LOGGER.info("Units return rejected: unknown stock, ticker={}, quantity={}",
                    command.ticker(), command.quantity());
            throw new UnknownStockException(unknown);
        }
        long available = availability.update(command.ticker(), stock -> {
            stock.release(command.quantity());
            return stock.availableUnits();
        });
        LOGGER.info("Units returned: ticker={}, quantity={}, available={}", command.ticker(), command.quantity(), available);
    }
}
