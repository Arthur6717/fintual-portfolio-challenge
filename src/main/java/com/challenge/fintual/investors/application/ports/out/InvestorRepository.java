package com.challenge.fintual.investors.application.ports.out;

import com.challenge.fintual.investors.domain.Investor;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** The investors (FR-001). Investors are immutable, so they are stored and returned as they are. */
public interface InvestorRepository {

    void save(Investor investor);

    Optional<Investor> findById(UUID investorId);

    /**
     * Every saved investor, for the listing (FR-013).
     *
     * @return each saved investor exactly once, in no particular order; never {@code null}, empty when there are
     *         none. Safe to call while investors are being saved: an investor is either returned complete or not
     *         yet.
     */
    List<Investor> findAll();
}
