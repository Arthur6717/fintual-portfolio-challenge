package com.challenge.fintual.portfoliomanagement.application.usecases;

import com.challenge.fintual.portfoliomanagement.application.ports.in.DropLevel;
import com.challenge.fintual.portfoliomanagement.application.ports.in.GetRebalancePort;
import com.challenge.fintual.portfoliomanagement.application.ports.in.GetRebalanceQuery;
import com.challenge.fintual.portfoliomanagement.application.ports.in.RebalanceAction;
import com.challenge.fintual.portfoliomanagement.application.ports.in.RebalanceView;
import com.challenge.fintual.portfoliomanagement.application.ports.in.SuggestionView;
import com.challenge.fintual.portfoliomanagement.application.ports.out.CurrentPriceProvider;
import com.challenge.fintual.portfoliomanagement.application.ports.out.LastClosePriceProvider;
import com.challenge.fintual.portfoliomanagement.application.ports.out.PortfolioRepository;
import com.challenge.fintual.portfoliomanagement.application.ports.out.RebalanceSettings;
import com.challenge.fintual.portfoliomanagement.domain.Holding;
import com.challenge.fintual.portfoliomanagement.domain.Portfolio;
import com.challenge.fintual.portfoliomanagement.domain.RebalanceCalculator;
import com.challenge.fintual.portfoliomanagement.domain.RebalanceReport;
import com.challenge.fintual.portfoliomanagement.domain.TargetAllocation;
import com.challenge.fintual.portfoliomanagement.domain.exceptions.PortfolioNotFoundException;
import com.challenge.fintual.shared.domain.annotations.UseCase;
import com.challenge.fintual.shared.domain.exceptions.DomainException;
import com.challenge.fintual.shared.domain.exceptions.NotFoundException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.math.BigDecimal;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * The rebalance report (FR-007): the challenge's "portfolio rebalance method" as seen from the API. The
 * calculation is the pure domain service {@link RebalanceCalculator}, not a {@code Portfolio} method
 * (domain.md, "Why the rebalance is a domain service").
 *
 * <p>Steps: load a snapshot of the portfolio (a stored copy, so holdings and allocation are consistent with
 * each other; research R7); require an allocation (FR-011); then request current prices once and last closes
 * once for every ticker held or allocated, so each ticker's single price is used in every step (FR-007,
 * clarified). The current-price call warms Market Data's history cache, so the last-close call is a hit
 * (NFR-010). Finally the calculator runs with the configured thresholds ({@link RebalanceSettings}).
 *
 * <p>A read-only simulation: it never saves, reserves units, or touches the balance, and takes no lock. A
 * portfolio that holds nothing gets an empty report with an invested value of 0.00 without asking for prices,
 * since {@code GOVT} never counts.
 *
 * <p>Logs one INFO line per rejection (unknown portfolio, no allocation, a price unavailable), with the portfolio
 * id and the reason, never the full request (NFR-007, SC-010; research R12).
 */
@UseCase
public class GetRebalanceUseCase implements GetRebalancePort {

    private static final Logger LOGGER = LoggerFactory.getLogger(GetRebalanceUseCase.class);
    private static final BigDecimal ZERO_AMOUNT = new BigDecimal("0.00");

    private final PortfolioRepository portfolios;
    private final CurrentPriceProvider currentPrices;
    private final LastClosePriceProvider lastCloses;
    private final RebalanceSettings settings;
    private final RebalanceCalculator calculator = new RebalanceCalculator();

    public GetRebalanceUseCase(PortfolioRepository portfolios, CurrentPriceProvider currentPrices,
                               LastClosePriceProvider lastCloses, RebalanceSettings settings) {
        this.portfolios = portfolios;
        this.currentPrices = currentPrices;
        this.lastCloses = lastCloses;
        this.settings = settings;
    }

    @Override
    public RebalanceView getRebalance(GetRebalanceQuery query) {
        try {
            return rebalance(query);
        } catch (DomainException | NotFoundException rejection) {
            LOGGER.info("Rebalance rejected: portfolioId={}, reason={}", query.portfolioId(), rejection.getMessage());
            throw rejection;
        }
    }

    private RebalanceView rebalance(GetRebalanceQuery query) {
        UUID portfolioId = query.portfolioId();
        Portfolio portfolio = portfolios.findById(portfolioId)
                .orElseThrow(() -> new PortfolioNotFoundException(portfolioId));
        TargetAllocation allocation = portfolio.requireAllocation();
        Map<String, Long> holdings = portfolio.holdings().stream()
                .collect(Collectors.toMap(Holding::ticker, Holding::quantity));
        if (holdings.isEmpty()) {
            return new RebalanceView(portfolioId, ZERO_AMOUNT, List.of());
        }
        Set<String> tickers = new HashSet<>(holdings.keySet());
        tickers.addAll(allocation.tickers());
        RebalanceReport report = calculator.calculate(portfolioId, holdings, allocation.weights(),
                currentPrices.currentPrices(tickers), lastCloses.lastCloses(tickers), settings.thresholds());
        return new RebalanceView(report.portfolioId(), report.investedValue(), report.suggestions().stream()
                .map(suggestion -> new SuggestionView(suggestion.ticker(),
                        RebalanceAction.valueOf(suggestion.action().name()), suggestion.quantity(),
                        suggestion.amount(), suggestion.dropPercent(), DropLevel.valueOf(suggestion.level().name())))
                .toList());
    }
}
