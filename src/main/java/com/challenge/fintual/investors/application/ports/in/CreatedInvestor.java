package com.challenge.fintual.investors.application.ports.in;

import java.util.UUID;

/**
 * @param investorId  the new investor
 * @param accountId   its single account
 * @param portfolioId that account's single portfolio
 */
public record CreatedInvestor(UUID investorId, UUID accountId, UUID portfolioId) {
}
