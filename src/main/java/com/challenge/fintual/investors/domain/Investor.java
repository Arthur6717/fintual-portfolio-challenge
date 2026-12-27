package com.challenge.fintual.investors.domain;

import com.challenge.fintual.investors.domain.exceptions.InvalidInvestorException;

import java.util.Objects;
import java.util.UUID;

/**
 * A person who invests through the service (FR-001). An investor has exactly one account (Accounts) and that
 * account has exactly one portfolio (Portfolio Management); both are referred to by id only, never by object
 * (architecture.md, "Between contexts").
 *
 * <p>Immutable: an investor is only created, never updated or deleted. Creation is orchestrated by
 * {@code CreateInvestorUseCase}: its id is drawn first, because the account must name its investor, then the
 * account is opened, then the portfolio is created, and only then is the investor built and saved
 * (data-model.md, "Investor").
 */
public final class Investor {

    private final UUID id;
    private final String name;
    private final UUID accountId;
    private final UUID portfolioId;

    private Investor(UUID id, String name, UUID accountId, UUID portfolioId) {
        this.id = id;
        this.name = name;
        this.accountId = accountId;
        this.portfolioId = portfolioId;
    }

    /**
     * Checks a name before anything is created for the investor, so a blank name creates nothing (FR-001).
     *
     * @return the name without surrounding spaces
     * @throws InvalidInvestorException if the name is missing or blank
     */
    public static String validName(String name) {
        if (name == null || name.isBlank()) {
            throw new InvalidInvestorException("An investor's name is required and must not be blank");
        }
        return name.trim();
    }

    /**
     * An investor with its account and portfolio already created.
     *
     * @throws InvalidInvestorException if the name is missing or blank
     */
    public static Investor create(UUID id, String name, UUID accountId, UUID portfolioId) {
        return new Investor(Objects.requireNonNull(id, "id"), validName(name),
                Objects.requireNonNull(accountId, "accountId"), Objects.requireNonNull(portfolioId, "portfolioId"));
    }

    public UUID id() {
        return id;
    }

    public String name() {
        return name;
    }

    public UUID accountId() {
        return accountId;
    }

    public UUID portfolioId() {
        return portfolioId;
    }
}
