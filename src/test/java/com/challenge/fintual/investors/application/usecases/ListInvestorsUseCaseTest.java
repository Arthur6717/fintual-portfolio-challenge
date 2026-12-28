package com.challenge.fintual.investors.application.usecases;

import com.challenge.fintual.investors.application.ports.in.InvestorList;
import com.challenge.fintual.investors.application.ports.in.InvestorSummary;
import com.challenge.fintual.investors.application.ports.in.ListInvestorsQuery;
import com.challenge.fintual.investors.application.ports.out.InvestorRepository;
import com.challenge.fintual.investors.domain.Investor;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

/**
 * FR-013: every investor is listed with its three ids, ordered by name with a language-neutral collation that
 * ignores letter case and accents, then by id compared as text (spec 002 data-model.md, "Ordering rule").
 */
@ExtendWith(MockitoExtension.class)
class ListInvestorsUseCaseTest {

    @Mock
    private InvestorRepository investors;

    private ListInvestorsUseCase useCase() {
        return new ListInvestorsUseCase(investors);
    }

    @Test
    void shouldMapEveryFieldWhenAnInvestorIsListed() {
        Investor ana = investor("Ana");
        when(investors.findAll()).thenReturn(List.of(ana));

        InvestorList list = useCase().listInvestors(new ListInvestorsQuery());

        assertThat(list.investors()).containsExactly(
                new InvestorSummary(ana.id(), "Ana", ana.accountId(), ana.portfolioId()));
    }

    @Test
    void shouldOrderByNameWhenTheRepositoryReturnsAnotherOrder() {
        when(investors.findAll()).thenReturn(List.of(investor("Carla"), investor("Ana"), investor("Bruno")));

        assertThat(names(useCase().listInvestors(new ListInvestorsQuery()))).containsExactly("Ana", "Bruno", "Carla");
    }

    @Test
    void shouldIgnoreAccentsWhenOrderingByName() {
        when(investors.findAll()).thenReturn(List.of(
                investor("Zoe"), investor("Álvaro"), investor("Alberto"), investor("Beatriz")));

        assertThat(names(useCase().listInvestors(new ListInvestorsQuery())))
                .containsExactly("Alberto", "Álvaro", "Beatriz", "Zoe");
    }

    @Test
    void shouldOrderByIdWhenNamesDifferOnlyInLetterCase() {
        Investor lowerWithHighId = investor(UUID.fromString("ffffffff-0000-0000-0000-000000000000"), "ana");
        Investor upperWithLowId = investor(UUID.fromString("00000000-0000-0000-0000-000000000000"), "Ana");
        when(investors.findAll()).thenReturn(List.of(investor("Bruno"), lowerWithHighId, upperWithLowId));

        assertThat(useCase().listInvestors(new ListInvestorsQuery()).investors())
                .extracting(InvestorSummary::investorId)
                .startsWith(upperWithLowId.id(), lowerWithHighId.id());
    }

    @Test
    void shouldOrderEqualNamesByIdTextWhenIdsWouldSortDifferentlyAsSignedNumbers() {
        // UUID.compareTo compares signed longs, giving 8…, f…, 0…; the text order is 0…, 8…, f….
        UUID f = UUID.fromString("f0000000-0000-4000-8000-000000000000");
        UUID eight = UUID.fromString("80000000-0000-4000-8000-000000000000");
        UUID zero = UUID.fromString("00000000-0000-4000-8000-000000000000");
        when(investors.findAll()).thenReturn(List.of(investor(f, "Ana"), investor(eight, "Ana"), investor(zero, "Ana")));

        assertThat(useCase().listInvestors(new ListInvestorsQuery()).investors())
                .extracting(InvestorSummary::investorId)
                .containsExactly(zero, eight, f);
    }

    @Test
    void shouldReturnAnEmptyListWhenThereAreNoInvestors() {
        when(investors.findAll()).thenReturn(List.of());

        assertThat(useCase().listInvestors(new ListInvestorsQuery()).investors()).isEmpty();
    }

    @Test
    void shouldReturnEqualResultsAndOnlyReadWhenListedTwice() {
        when(investors.findAll()).thenReturn(List.of(investor("Bruno"), investor("Ana")));
        ListInvestorsUseCase useCase = useCase();

        InvestorList first = useCase.listInvestors(new ListInvestorsQuery());
        InvestorList second = useCase.listInvestors(new ListInvestorsQuery());

        assertThat(second).isEqualTo(first);
        verify(investors, times(2)).findAll();
        verifyNoMoreInteractions(investors);
    }

    private static List<String> names(InvestorList list) {
        return list.investors().stream().map(InvestorSummary::name).toList();
    }

    private static Investor investor(String name) {
        return investor(UUID.randomUUID(), name);
    }

    private static Investor investor(UUID id, String name) {
        return Investor.create(id, name, UUID.randomUUID(), UUID.randomUUID());
    }
}
