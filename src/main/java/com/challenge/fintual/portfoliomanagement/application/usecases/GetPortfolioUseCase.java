package com.challenge.fintual.portfoliomanagement.application.usecases;

import com.challenge.fintual.portfoliomanagement.application.ports.in.GetPortfolioPort;
import com.challenge.fintual.portfoliomanagement.application.ports.in.GetPortfolioQuery;
import com.challenge.fintual.portfoliomanagement.application.ports.in.HoldingView;
import com.challenge.fintual.portfoliomanagement.application.ports.in.PortfolioView;
import com.challenge.fintual.portfoliomanagement.application.ports.out.AccountBalances;
import com.challenge.fintual.portfoliomanagement.application.ports.out.AccountLocks;
import com.challenge.fintual.portfoliomanagement.application.ports.out.PortfolioRepository;
import com.challenge.fintual.portfoliomanagement.domain.Portfolio;
import com.challenge.fintual.portfoliomanagement.domain.exceptions.PortfolioNotFoundException;
import com.challenge.fintual.shared.domain.annotations.UseCase;
import com.challenge.fintual.shared.domain.exceptions.NotFoundException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Views a portfolio: its holdings, sorted by ticker, and its account's {@code GOVT} balance (FR-003).
 *
 * <p>The holdings and the balance are read together under the investor's account lock, so the view never
 * shows an order half done (e.g. shares added but not yet paid for; research R7). The portfolio is read once
 * outside the lock only to learn its account, then again under it. A concurrent deposit may still land right
 * after the read: it only adds money and takes no order lock (architecture.md, "Thread safety").
 *
 * <p>Logs one INFO line when the portfolio is unknown, with its id and the reason (NFR-007, SC-010; research
 * R12).
 */
@UseCase
public class GetPortfolioUseCase implements GetPortfolioPort {

    private static final Logger LOGGER = LoggerFactory.getLogger(GetPortfolioUseCase.class);

    private final PortfolioRepository portfolios;
    private final AccountBalances balances;
    private final AccountLocks locks;

    public GetPortfolioUseCase(PortfolioRepository portfolios, AccountBalances balances, AccountLocks locks) {
        this.portfolios = portfolios;
        this.balances = balances;
        this.locks = locks;
    }

    @Override
    public PortfolioView getPortfolio(GetPortfolioQuery query) {
        try {
            return view(query);
        } catch (NotFoundException rejection) {
            LOGGER.info("Portfolio view rejected: portfolioId={}, reason={}", query.portfolioId(),
                    rejection.getMessage());
            throw rejection;
        }
    }

    private PortfolioView view(GetPortfolioQuery query) {
        UUID portfolioId = query.portfolioId();
        UUID accountId = load(portfolioId).accountId();
        return locks.withLock(accountId, () -> {
            Portfolio portfolio = load(portfolioId);
            BigDecimal balance = balances.balanceOf(accountId);
            return new PortfolioView(portfolio.id(), accountId,
                    portfolio.holdings().stream()
                            .map(holding -> new HoldingView(holding.ticker(), holding.quantity()))
                            .toList(),
                    balance);
        });
    }

    private Portfolio load(UUID portfolioId) {
        return portfolios.findById(portfolioId).orElseThrow(() -> new PortfolioNotFoundException(portfolioId));
    }
}
