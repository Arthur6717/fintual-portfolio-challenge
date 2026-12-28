package com.challenge.fintual.portfoliomanagement.application.usecases;

import com.challenge.fintual.portfoliomanagement.application.ports.in.GetPortfolioQuery;
import com.challenge.fintual.portfoliomanagement.application.ports.in.PortfolioView;
import com.challenge.fintual.portfoliomanagement.application.ports.out.AccountBalances;
import com.challenge.fintual.portfoliomanagement.application.ports.out.AccountLocks;
import com.challenge.fintual.portfoliomanagement.application.ports.out.PortfolioRepository;
import com.challenge.fintual.portfoliomanagement.domain.Portfolio;
import com.challenge.fintual.portfoliomanagement.domain.exceptions.PortfolioNotFoundException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Supplier;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * FR-003: the view shows the holdings and the {@code GOVT} balance, read under the investor's account lock so
 * they are consistent with any order in progress (research R7).
 */
@ExtendWith(MockitoExtension.class)
class GetPortfolioUseCaseTest {

    @Mock
    private PortfolioRepository portfolios;
    @Mock
    private AccountBalances balances;
    @Mock
    private AccountLocks locks;

    private final Portfolio portfolio = Portfolio.create(UUID.randomUUID());

    private GetPortfolioUseCase useCase() {
        return new GetPortfolioUseCase(portfolios, balances, locks);
    }

    @Test
    void shouldShowNoHoldingsAndTheGovtBalanceWhenThePortfolioIsNew() {
        when(portfolios.findById(portfolio.id())).thenReturn(Optional.of(portfolio));
        runActionsUnderLock(new AtomicBoolean());
        when(balances.balanceOf(portfolio.accountId())).thenReturn(new BigDecimal("1000.00"));

        PortfolioView view = useCase().getPortfolio(new GetPortfolioQuery(portfolio.id()));

        assertThat(view).isEqualTo(new PortfolioView(
                portfolio.id(), portfolio.accountId(), List.of(), new BigDecimal("1000.00")));
    }

    @Test
    void shouldReadThePortfolioAndTheBalanceWhileHoldingTheAccountLock() {
        AtomicBoolean locked = new AtomicBoolean();
        runActionsUnderLock(locked);
        AtomicBoolean portfolioReadUnderLock = new AtomicBoolean();
        when(portfolios.findById(portfolio.id())).thenAnswer(invocation -> {
            portfolioReadUnderLock.compareAndSet(false, locked.get());
            return Optional.of(portfolio);
        });
        AtomicBoolean balanceReadUnderLock = new AtomicBoolean();
        when(balances.balanceOf(portfolio.accountId())).thenAnswer(invocation -> {
            balanceReadUnderLock.set(locked.get());
            return new BigDecimal("1.00");
        });

        useCase().getPortfolio(new GetPortfolioQuery(portfolio.id()));

        assertThat(portfolioReadUnderLock).as("the portfolio is read again under the lock").isTrue();
        assertThat(balanceReadUnderLock).as("the balance is read under the lock").isTrue();
    }

    @Test
    void shouldRejectTheQueryWhenThePortfolioIsUnknown() {
        UUID unknown = UUID.randomUUID();
        when(portfolios.findById(unknown)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> useCase().getPortfolio(new GetPortfolioQuery(unknown)))
                .isInstanceOf(PortfolioNotFoundException.class)
                .hasMessageContaining(unknown.toString());
        verifyNoInteractions(locks, balances);
    }

    /** Makes the mocked lock run each action, flagging while it does so. */
    @SuppressWarnings("unchecked")
    private void runActionsUnderLock(AtomicBoolean locked) {
        when(locks.withLock(eq(portfolio.accountId()), any())).thenAnswer(invocation -> {
            locked.set(true);
            try {
                return ((Supplier<Object>) invocation.getArgument(1)).get();
            } finally {
                locked.set(false);
            }
        });
    }
}
