package com.challenge.fintual.investors.application.ports.in;

/**
 * Lists every investor with its account and portfolio ids (FR-013): the ones created through the API (FR-001)
 * and the ones seeded at startup (NFR-008) alike.
 *
 * <p>The order is by name, compared with a language-neutral collation that ignores letter case and accents
 * ({@code Collator} for {@code Locale.ROOT} at {@code PRIMARY} strength), then by id compared as its canonical
 * lowercase text. With no investors the list is empty.
 *
 * <p>A read: it never changes state and takes no lock. An investor being created at the same moment is either
 * listed complete or not yet.
 */
public interface ListInvestorsPort {

    /** @return every investor, in the FR-013 order; never {@code null} */
    InvestorList listInvestors(ListInvestorsQuery query);
}
