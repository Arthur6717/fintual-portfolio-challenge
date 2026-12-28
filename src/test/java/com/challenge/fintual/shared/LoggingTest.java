package com.challenge.fintual.shared;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.challenge.fintual.accounts.application.ports.in.DepositCommand;
import com.challenge.fintual.accounts.application.ports.out.AccountRepository;
import com.challenge.fintual.accounts.application.ports.out.DepositRepository;
import com.challenge.fintual.accounts.application.usecases.DepositUseCase;
import com.challenge.fintual.accounts.domain.exceptions.AccountNotFoundException;
import com.challenge.fintual.accounts.domain.exceptions.InvalidAmountException;
import com.challenge.fintual.entrypoints.api.ApiExceptionHandler;
import com.challenge.fintual.entrypoints.api.InvalidRequestException;
import com.challenge.fintual.marketdata.domain.exceptions.PriceUnavailableException;
import com.challenge.fintual.portfoliomanagement.application.ports.in.BuyStocksCommand;
import com.challenge.fintual.portfoliomanagement.application.ports.in.GetPortfolioQuery;
import com.challenge.fintual.portfoliomanagement.application.ports.in.GetRebalanceQuery;
import com.challenge.fintual.portfoliomanagement.application.ports.in.OrderResult;
import com.challenge.fintual.portfoliomanagement.application.ports.in.OrderType;
import com.challenge.fintual.portfoliomanagement.application.ports.in.SellStocksCommand;
import com.challenge.fintual.portfoliomanagement.application.ports.out.AccountBalances;
import com.challenge.fintual.portfoliomanagement.application.ports.out.AccountLocks;
import com.challenge.fintual.portfoliomanagement.application.ports.out.CurrentPriceProvider;
import com.challenge.fintual.portfoliomanagement.application.ports.out.LastClosePriceProvider;
import com.challenge.fintual.portfoliomanagement.application.ports.out.PortfolioRepository;
import com.challenge.fintual.portfoliomanagement.application.ports.out.RebalanceSettings;
import com.challenge.fintual.portfoliomanagement.application.ports.out.StockCatalog;
import com.challenge.fintual.portfoliomanagement.application.ports.out.StockUnits;
import com.challenge.fintual.portfoliomanagement.application.ports.out.StockUnits.ReservationMode;
import com.challenge.fintual.portfoliomanagement.application.usecases.BuyStocksUseCase;
import com.challenge.fintual.portfoliomanagement.application.usecases.GetPortfolioUseCase;
import com.challenge.fintual.portfoliomanagement.application.usecases.GetRebalanceUseCase;
import com.challenge.fintual.portfoliomanagement.application.usecases.SellStocksUseCase;
import com.challenge.fintual.portfoliomanagement.domain.Portfolio;
import com.challenge.fintual.portfoliomanagement.domain.TargetAllocation;
import com.challenge.fintual.portfoliomanagement.domain.exceptions.AllocationNotDefinedException;
import com.challenge.fintual.portfoliomanagement.domain.exceptions.InsufficientFundsException;
import com.challenge.fintual.portfoliomanagement.domain.exceptions.InsufficientHoldingsException;
import com.challenge.fintual.portfoliomanagement.domain.exceptions.PortfolioNotFoundException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.slf4j.LoggerFactory;
import org.springframework.mock.web.MockHttpServletRequest;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.when;

/**
 * SC-010, NFR-007 (research R12): every order, deposit and rejection leaves exactly one INFO entry with its ids
 * and its ticker and quantity or amount, and no entry contains a full request.
 *
 * <p>The real use cases run with their outbound ports mocked; a Logback {@link ListAppender} is attached to the
 * logger of each class that logs these events. A 400 rejected by a controller's request checks never reaches a
 * use case, so it is logged once by {@link ApiExceptionHandler}.
 */
@ExtendWith(MockitoExtension.class)
class LoggingTest {

    private static final BigDecimal PRICE = new BigDecimal("100.00");
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-27T10:00:00Z"), ZoneOffset.UTC);
    private static final List<Class<?>> LOGGING_CLASSES = List.of(BuyStocksUseCase.class, SellStocksUseCase.class,
            DepositUseCase.class, GetRebalanceUseCase.class, GetPortfolioUseCase.class, ApiExceptionHandler.class);

    @Mock
    private PortfolioRepository portfolios;
    @Mock
    private AccountBalances balances;
    @Mock
    private AccountLocks locks;
    @Mock
    private CurrentPriceProvider prices;
    @Mock
    private StockUnits units;
    @Mock
    private StockCatalog catalog;
    @Mock
    private LastClosePriceProvider lastCloses;
    @Mock
    private RebalanceSettings rebalanceSettings;
    @Mock
    private AccountRepository accounts;
    @Mock
    private DepositRepository deposits;

    private final ListAppender<ILoggingEvent> appender = new ListAppender<>();
    private final List<Logger> loggers = new ArrayList<>();
    private final Portfolio portfolio = Portfolio.create(UUID.randomUUID());

    @BeforeEach
    void captureLogs() {
        appender.start();
        for (Class<?> type : LOGGING_CLASSES) {
            Logger logger = (Logger) LoggerFactory.getLogger(type);
            logger.addAppender(appender);
            loggers.add(logger);
        }
    }

    @AfterEach
    void releaseLogs() {
        loggers.forEach(logger -> logger.detachAppender(appender));
        appender.stop();
    }

    @BeforeEach
    void knownPortfolioAndStock() {
        portfolio.addStocks("AAPL", 2);
        lenient().when(portfolios.findById(portfolio.id())).thenAnswer(invocation -> Optional.of(portfolio.copy()));
        lenient().when(catalog.unknownOf(Set.of("AAPL"))).thenReturn(Set.of());
        lenient().when(prices.currentPrices(Set.of("AAPL"))).thenReturn(Map.of("AAPL", PRICE));
        lenient().when(locks.withLock(any(), any())).thenAnswer(invocation -> {
            Supplier<?> action = invocation.getArgument(1);
            return action.get();
        });
    }

    @Test
    void shouldLogOneInfoEntryWithIdsTickerAndQuantityWhenBuyOrderIsProcessed() {
        when(units.available("AAPL")).thenReturn(100L);
        when(balances.balanceOf(portfolio.accountId())).thenReturn(new BigDecimal("1000.00"));
        when(units.reserve("AAPL", 3, ReservationMode.ALL_OR_NOTHING)).thenReturn(3L);

        OrderResult result = buyStocks().buyStocks(
                new BuyStocksCommand(portfolio.id(), "AAPL", 3, OrderType.FILL_OR_KILL));

        assertThat(singleInfoMessage()).contains("Buy order processed", "orderId=" + result.orderId(),
                "portfolioId=" + portfolio.id(), "ticker=AAPL", "requested=3", "executed=3", "amount=300.00");
    }

    @Test
    void shouldLogOneInfoEntryWhenBuyOrderIsCancelled() {
        when(units.available("AAPL")).thenReturn(1L);

        OrderResult result = buyStocks().buyStocks(
                new BuyStocksCommand(portfolio.id(), "AAPL", 3, OrderType.FILL_OR_KILL));

        assertThat(singleInfoMessage()).contains("Buy order processed", "orderId=" + result.orderId(),
                "portfolioId=" + portfolio.id(), "ticker=AAPL", "requested=3", "executed=0", "status=CANCELLED");
    }

    @Test
    void shouldLogOneInfoEntryWithIdsTickerAndQuantityWhenBuyOrderIsRejected() {
        when(units.available("AAPL")).thenReturn(100L);
        when(balances.balanceOf(portfolio.accountId())).thenReturn(new BigDecimal("10.00"));

        assertThatThrownBy(() -> buyStocks().buyStocks(
                new BuyStocksCommand(portfolio.id(), "AAPL", 3, OrderType.FILL_OR_KILL)))
                .isInstanceOf(InsufficientFundsException.class);

        assertThat(singleInfoMessage()).contains("Buy order rejected", "portfolioId=" + portfolio.id(),
                "ticker=AAPL", "quantity=3", "reason=");
    }

    @Test
    void shouldLogOneInfoEntryWithIdsTickerAndQuantityWhenSellOrderIsProcessed() {
        OrderResult result = sellStocks().sellStocks(new SellStocksCommand(portfolio.id(), "AAPL", 2));

        assertThat(singleInfoMessage()).contains("Sell order processed", "orderId=" + result.orderId(),
                "portfolioId=" + portfolio.id(), "ticker=AAPL", "requested=2", "executed=2", "amount=200.00");
    }

    @Test
    void shouldLogOneInfoEntryWithIdsTickerAndQuantityWhenSellOrderIsRejected() {
        assertThatThrownBy(() -> sellStocks().sellStocks(new SellStocksCommand(portfolio.id(), "AAPL", 5)))
                .isInstanceOf(InsufficientHoldingsException.class);

        assertThat(singleInfoMessage()).contains("Sell order rejected", "portfolioId=" + portfolio.id(),
                "ticker=AAPL", "quantity=5", "reason=");
    }

    @Test
    void shouldLogOneInfoEntryWithIdsAndAmountWhenDepositIsRecorded() {
        UUID accountId = UUID.randomUUID();
        when(accounts.<BigDecimal>update(eq(accountId), any())).thenReturn(Optional.of(new BigDecimal("1250.50")));

        UUID depositId = depositUseCase().deposit(new DepositCommand(accountId, new BigDecimal("250.50"))).depositId();

        assertThat(singleInfoMessage()).contains("Deposit recorded", "depositId=" + depositId,
                "accountId=" + accountId, "amount=250.50", "balance=1250.50");
    }

    @Test
    void shouldLogOneInfoEntryWithIdAndAmountWhenDepositAmountIsRejected() {
        UUID accountId = UUID.randomUUID();

        assertThatThrownBy(() -> depositUseCase().deposit(new DepositCommand(accountId, new BigDecimal("10.005"))))
                .isInstanceOf(InvalidAmountException.class);

        assertThat(singleInfoMessage()).contains("Deposit rejected", "accountId=" + accountId, "amount=10.005");
    }

    @Test
    void shouldLogOneInfoEntryWithIdAndAmountWhenDepositAccountIsUnknown() {
        UUID accountId = UUID.randomUUID();
        when(accounts.<BigDecimal>update(eq(accountId), any())).thenReturn(Optional.empty());

        assertThatThrownBy(() -> depositUseCase().deposit(new DepositCommand(accountId, new BigDecimal("20.00"))))
                .isInstanceOf(AccountNotFoundException.class);

        assertThat(singleInfoMessage()).contains("Deposit rejected", "accountId=" + accountId, "amount=20.00",
                "account not found");
    }

    @Test
    void shouldLogOneInfoEntryWithPortfolioIdWhenRebalanceHasNoAllocation() {
        assertThatThrownBy(() -> getRebalance().getRebalance(new GetRebalanceQuery(portfolio.id())))
                .isInstanceOf(AllocationNotDefinedException.class);

        assertThat(singleInfoMessage()).contains("Rebalance rejected", "portfolioId=" + portfolio.id(), "reason=");
    }

    @Test
    void shouldLogOneInfoEntryWithPortfolioIdWhenRebalancePortfolioIsUnknown() {
        UUID unknown = UUID.randomUUID();

        assertThatThrownBy(() -> getRebalance().getRebalance(new GetRebalanceQuery(unknown)))
                .isInstanceOf(PortfolioNotFoundException.class);

        assertThat(singleInfoMessage()).contains("Rebalance rejected", "portfolioId=" + unknown, "reason=");
    }

    @Test
    void shouldLogOneInfoEntryWithPortfolioIdAndTickerWhenRebalancePriceIsUnavailable() {
        portfolio.replaceAllocation(TargetAllocation.of(List.of(
                new TargetAllocation.Weight("AAPL", new BigDecimal("100.00")))));
        doThrow(new PriceUnavailableException(List.of("AAPL"))).when(prices).currentPrices(any());

        assertThatThrownBy(() -> getRebalance().getRebalance(new GetRebalanceQuery(portfolio.id())))
                .isInstanceOf(PriceUnavailableException.class);

        assertThat(singleInfoMessage()).contains("Rebalance rejected", "portfolioId=" + portfolio.id(),
                "reason=", "AAPL");
    }

    @Test
    void shouldLogOneInfoEntryWithPortfolioIdWhenViewedPortfolioIsUnknown() {
        UUID unknown = UUID.randomUUID();

        assertThatThrownBy(() -> getPortfolio().getPortfolio(new GetPortfolioQuery(unknown)))
                .isInstanceOf(PortfolioNotFoundException.class);

        assertThat(singleInfoMessage()).contains("Portfolio view rejected", "portfolioId=" + unknown, "reason=");
    }

    @Test
    void shouldLogOneInfoEntryWithPathIdsAndNoBodyWhenRequestCheckRejectsIt() {
        UUID accountId = UUID.randomUUID();
        MockHttpServletRequest request = new MockHttpServletRequest("POST",
                "/api/v1/accounts/" + accountId + "/deposits");
        request.setContent("{\"amount\":10.005}".getBytes());

        new ApiExceptionHandler().handleInvalidRequest(
                new InvalidRequestException("amount must have at most 2 decimals"), request);

        assertThat(singleInfoMessage()).contains("Request rejected", "method=POST", accountId.toString(),
                "reason=amount must have at most 2 decimals").doesNotContain("10.005");
    }

    private BuyStocksUseCase buyStocks() {
        return new BuyStocksUseCase(portfolios, balances, locks, prices, units, catalog);
    }

    private SellStocksUseCase sellStocks() {
        return new SellStocksUseCase(portfolios, balances, locks, prices, units, catalog);
    }

    private GetRebalanceUseCase getRebalance() {
        return new GetRebalanceUseCase(portfolios, prices, lastCloses, rebalanceSettings);
    }

    private GetPortfolioUseCase getPortfolio() {
        return new GetPortfolioUseCase(portfolios, balances, locks);
    }

    private DepositUseCase depositUseCase() {
        return new DepositUseCase(accounts, deposits, CLOCK);
    }

    /** The only INFO entry logged, after checking that no entry holds a full request (a record or JSON body). */
    private String singleInfoMessage() {
        List<String> info = appender.list.stream()
                .filter(event -> event.getLevel() == Level.INFO)
                .map(ILoggingEvent::getFormattedMessage)
                .toList();
        assertThat(info).hasSize(1);
        assertThat(appender.list).extracting(ILoggingEvent::getFormattedMessage)
                .noneMatch(message -> message.contains("Command[") || message.contains("Request[")
                        || message.contains("{\""));
        return info.getFirst();
    }
}
