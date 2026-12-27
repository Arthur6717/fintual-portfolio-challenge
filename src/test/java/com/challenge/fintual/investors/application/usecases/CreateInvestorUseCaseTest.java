package com.challenge.fintual.investors.application.usecases;

import com.challenge.fintual.investors.application.ports.in.CreateInvestorCommand;
import com.challenge.fintual.investors.application.ports.in.CreatedInvestor;
import com.challenge.fintual.investors.application.ports.out.AccountOpener;
import com.challenge.fintual.investors.application.ports.out.InvestorRepository;
import com.challenge.fintual.investors.application.ports.out.PortfolioCreator;
import com.challenge.fintual.investors.domain.Investor;
import com.challenge.fintual.investors.domain.exceptions.InvalidInvestorException;
import com.challenge.fintual.shared.domain.exceptions.DomainException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/** FR-001: creating an investor opens its account, then creates its portfolio, then saves the investor. */
@ExtendWith(MockitoExtension.class)
class CreateInvestorUseCaseTest {

    private static final UUID ACCOUNT_ID = UUID.randomUUID();
    private static final UUID PORTFOLIO_ID = UUID.randomUUID();

    @Mock
    private InvestorRepository investors;
    @Mock
    private AccountOpener accountOpener;
    @Mock
    private PortfolioCreator portfolioCreator;

    private CreateInvestorUseCase useCase() {
        return new CreateInvestorUseCase(investors, accountOpener, portfolioCreator);
    }

    @Test
    void shouldOpenTheAccountThenCreateThePortfolioThenSaveTheInvestorWhenCreated() {
        BigDecimal initialBalance = new BigDecimal("1000.00");
        when(accountOpener.open(any(), eq(initialBalance))).thenReturn(ACCOUNT_ID);
        when(portfolioCreator.create(ACCOUNT_ID)).thenReturn(PORTFOLIO_ID);

        CreatedInvestor created = useCase().createInvestor(new CreateInvestorCommand(" Ana ", initialBalance));

        InOrder order = inOrder(accountOpener, portfolioCreator, investors);
        ArgumentCaptor<UUID> investorId = ArgumentCaptor.forClass(UUID.class);
        order.verify(accountOpener).open(investorId.capture(), eq(initialBalance));
        order.verify(portfolioCreator).create(ACCOUNT_ID);
        ArgumentCaptor<Investor> saved = ArgumentCaptor.forClass(Investor.class);
        order.verify(investors).save(saved.capture());

        assertThat(created).isEqualTo(new CreatedInvestor(investorId.getValue(), ACCOUNT_ID, PORTFOLIO_ID));
        assertThat(saved.getValue().id()).isEqualTo(investorId.getValue());
        assertThat(saved.getValue().name()).isEqualTo("Ana");
        assertThat(saved.getValue().accountId()).isEqualTo(ACCOUNT_ID);
        assertThat(saved.getValue().portfolioId()).isEqualTo(PORTFOLIO_ID);
    }

    @Test
    void shouldCreateNothingWhenTheNameIsBlank() {
        assertThatThrownBy(() -> useCase().createInvestor(new CreateInvestorCommand("  ", BigDecimal.TEN)))
                .isInstanceOf(InvalidInvestorException.class);
        verifyNoInteractions(accountOpener, portfolioCreator, investors);
    }

    @Test
    void shouldCreateNoPortfolioNorInvestorWhenTheAccountIsRejected() {
        when(accountOpener.open(any(), any())).thenThrow(new RejectedAmount());

        assertThatThrownBy(() -> useCase().createInvestor(new CreateInvestorCommand("Ana", new BigDecimal("-1"))))
                .isInstanceOf(RejectedAmount.class);
        verifyNoInteractions(portfolioCreator, investors);
    }

    /** Stands in for Accounts' own exception, which this context never imports. */
    private static final class RejectedAmount extends DomainException {
        RejectedAmount() {
            super("Initial balance must not be negative");
        }
    }
}
