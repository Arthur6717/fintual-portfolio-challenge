package com.challenge.fintual.marketdata.infrastructure.pricing;

import com.challenge.fintual.marketdata.domain.DailyClose;
import com.challenge.fintual.marketdata.domain.PriceHistory;
import com.challenge.fintual.marketdata.infrastructure.config.MarketDataProperties;
import com.challenge.fintual.marketdata.testsupport.FixedStockCatalog;
import com.challenge.fintual.marketdata.testsupport.MarketDataPropertiesFixture;
import com.challenge.fintual.shared.domain.Amounts;
import com.challenge.fintual.shared.infrastructure.config.SimulationProperties;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class PriceHistoryGeneratorTest {

    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-27T10:15:00Z"), ZoneOffset.UTC);
    private static final LocalDate LAST_DAY = LocalDate.of(2026, 12, 26);
    private static final LocalDate FIRST_DAY = LAST_DAY.minusMonths(3).plusDays(1);
    private static final BigDecimal HUNDRED = new BigDecimal("100");

    private final FixedStockCatalog catalog = new FixedStockCatalog("MSFT", "AAPL", "NVDA");

    @Test
    void shouldGenerateOneClosePerCalendarDayWhenSpanningThreeMonthsBeforeToday() {
        List<PriceHistory> histories = generator(MarketDataPropertiesFixture.defaults().build(), 42L).generate();

        long expectedDays = ChronoUnit.DAYS.between(FIRST_DAY, LAST_DAY) + 1;
        assertThat(histories).extracting(PriceHistory::ticker).containsExactly("AAPL", "MSFT", "NVDA");
        for (PriceHistory history : histories) {
            List<DailyClose> closes = history.closes();
            assertThat(closes).hasSize((int) expectedDays);
            assertThat(closes.getFirst().date()).isEqualTo(FIRST_DAY);
            assertThat(closes.getLast().date()).isEqualTo(LAST_DAY);
            for (int i = 1; i < closes.size(); i++) {
                assertThat(closes.get(i).date()).isEqualTo(closes.get(i - 1).date().plusDays(1));
            }
        }
    }

    @Test
    void shouldDrawTheFirstCloseWithinTheStartingPriceWhenGenerating() {
        List<PriceHistory> histories = generator(MarketDataPropertiesFixture.defaults().build(), 42L).generate();

        for (PriceHistory history : histories) {
            BigDecimal first = history.closes().getFirst().close();
            assertThat(first).isBetween(new BigDecimal("50.00"), new BigDecimal("500.00"));
            assertThat(first.scale()).isEqualTo(2);
        }
    }

    @Test
    void shouldKeepConsecutiveClosesWithinTheDailyVariationWhenGenerating() {
        List<PriceHistory> histories = generator(MarketDataPropertiesFixture.defaults().build(), 42L).generate();

        for (PriceHistory history : histories) {
            List<DailyClose> closes = history.closes();
            for (int i = 1; i < closes.size(); i++) {
                BigDecimal previous = closes.get(i - 1).close();
                BigDecimal lowest = applied(previous, "-7.00").max(new BigDecimal("1.00"));
                BigDecimal highest = applied(previous, "7.00").max(new BigDecimal("1.00"));
                assertThat(closes.get(i).close()).isBetween(lowest, highest);
            }
        }
    }

    @Test
    void shouldNeverGoBelowTheMinimumCloseWhenPricesKeepFalling() {
        MarketDataProperties properties = MarketDataPropertiesFixture.defaults()
                .startingPrice("1.00", "1.10")
                .dailyVariation("-7.00", "-1.00")
                .build();

        List<PriceHistory> histories = generator(properties, 42L).generate();

        for (PriceHistory history : histories) {
            assertThat(history.closes()).allSatisfy(close ->
                    assertThat(close.close()).isGreaterThanOrEqualTo(new BigDecimal("1.00")));
            assertThat(history.lastClose()).contains(new BigDecimal("1.00"));
        }
    }

    @Test
    void shouldGenerateAnIdenticalHistoryWhenTheSeedIsTheSame() {
        MarketDataProperties properties = MarketDataPropertiesFixture.defaults().build();

        List<PriceHistory> first = generator(properties, 42L).generate();
        List<PriceHistory> second = generator(properties, 42L).generate();

        assertThat(first).hasSameSizeAs(second);
        for (int i = 0; i < first.size(); i++) {
            assertThat(first.get(i).ticker()).isEqualTo(second.get(i).ticker());
            assertThat(first.get(i).closes()).isEqualTo(second.get(i).closes());
        }
    }

    @Test
    void shouldWriteTheResearchR2FormatWhenWritingTheFile(@TempDir Path directory) {
        PriceHistoryGenerator generator = generator(MarketDataPropertiesFixture.defaults().build(), 42L);
        List<PriceHistory> histories = generator.generate();
        Path file = directory.resolve("history.json");

        generator.write(histories, file);

        assertThat(Files.exists(file)).isTrue();
        JsonNode root = JsonMapper.builder().build().readTree(file.toFile());
        assertThat(root.isObject()).isTrue();
        assertThat(root.propertyNames()).containsExactly("AAPL", "MSFT", "NVDA");
        JsonNode aapl = root.get("AAPL");
        assertThat(aapl.isArray()).isTrue();
        assertThat(aapl.size()).isEqualTo(histories.getFirst().closes().size());
        JsonNode firstEntry = aapl.get(0);
        assertThat(firstEntry.get("date").asString()).isEqualTo(FIRST_DAY.toString());
        assertThat(firstEntry.get("close").isNumber()).isTrue();
        assertThat(firstEntry.get("close").decimalValue())
                .isEqualByComparingTo(histories.getFirst().closes().getFirst().close());
        assertThat(PriceHistoryJson.read(file).get("AAPL").closes()).isEqualTo(histories.getFirst().closes());
    }

    private PriceHistoryGenerator generator(MarketDataProperties properties, Long seed) {
        return new PriceHistoryGenerator(catalog, properties, new SimulationProperties(seed), CLOCK);
    }

    private static BigDecimal applied(BigDecimal close, String variation) {
        return Amounts.truncate(Amounts.divide(close.multiply(HUNDRED.add(new BigDecimal(variation))), HUNDRED));
    }
}
