package com.challenge.fintual.portfoliomanagement.application.ports.in;

import java.util.UUID;

/** @param portfolioId the id of the portfolio just created */
public record CreatedPortfolio(UUID portfolioId) {
}
