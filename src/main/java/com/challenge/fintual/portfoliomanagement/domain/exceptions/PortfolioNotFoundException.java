package com.challenge.fintual.portfoliomanagement.domain.exceptions;

import com.challenge.fintual.shared.domain.exceptions.NotFoundException;

import java.util.UUID;

/** No portfolio has the given id (FR-003). Mapped to 404 (research R9). */
public class PortfolioNotFoundException extends NotFoundException {

    public PortfolioNotFoundException(UUID portfolioId) {
        super("Portfolio not found: " + portfolioId);
    }
}
