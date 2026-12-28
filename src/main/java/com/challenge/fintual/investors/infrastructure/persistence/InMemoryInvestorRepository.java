package com.challenge.fintual.investors.infrastructure.persistence;

import com.challenge.fintual.investors.application.ports.out.InvestorRepository;
import com.challenge.fintual.investors.domain.Investor;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

/**
 * The investors, in memory (FR-001, FR-013, NFR-001). Investors are immutable, so no copies are needed; the
 * {@link ConcurrentHashMap} makes concurrent creations safe (NFR-003).
 */
@Repository
public class InMemoryInvestorRepository implements InvestorRepository {

    private final ConcurrentMap<UUID, Investor> investors = new ConcurrentHashMap<>();

    @Override
    public void save(Investor investor) {
        investors.put(investor.id(), investor);
    }

    @Override
    public Optional<Investor> findById(UUID investorId) {
        return Optional.ofNullable(investors.get(investorId));
    }

    /**
     * A copy of the values, in no particular order (FR-013). No lock is needed (NFR-003):
     * <ul>
     *   <li>the map's iteration is weakly consistent, so it never fails during concurrent saves and returns each
     *       entry at most once;</li>
     *   <li>an {@link Investor} is immutable and saved only once its account and portfolio exist, so every listed
     *       item is complete;</li>
     *   <li>investors are never removed or replaced, so no listed investor can disappear or change.</li>
     * </ul>
     * The listing reads no money or units, so it does not need a strict point-in-time snapshot.
     */
    @Override
    public List<Investor> findAll() {
        return List.copyOf(investors.values());
    }
}
