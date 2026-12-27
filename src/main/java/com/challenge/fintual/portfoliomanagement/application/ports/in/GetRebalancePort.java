package com.challenge.fintual.portfoliomanagement.application.ports.in;

import com.challenge.fintual.portfoliomanagement.domain.exceptions.AllocationNotDefinedException;
import com.challenge.fintual.portfoliomanagement.domain.exceptions.PortfolioNotFoundException;

/**
 * The rebalance report (FR-007): which stocks to sell and which to buy so the portfolio matches its target
 * allocation. This is the challenge's "portfolio rebalance method" as seen from the API; the calculation
 * itself is the domain service {@code RebalanceCalculator} (domain.md). A read-only simulation: it never buys,
 * sells or changes anything.
 */
public interface GetRebalancePort {

    /**
     * @throws PortfolioNotFoundException     if the portfolio does not exist
     * @throws AllocationNotDefinedException  if the portfolio has no allocation (FR-011)
     */
    RebalanceView getRebalance(GetRebalanceQuery query);
}
