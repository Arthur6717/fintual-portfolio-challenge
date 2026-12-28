package com.challenge.fintual.marketdata.infrastructure.persistence;

import com.challenge.fintual.marketdata.domain.Stock;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ByteArrayResource;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** FR-008: the NASDAQ-100 catalog, loaded once from the classpath, sorted and without {@code GOVT}. */
class ClasspathStockCatalogRepositoryTest {

    @Test
    void shouldLoadTheNasdaq100SortedAndWithoutGovtWhenUsingTheBundledCatalog() {
        ClasspathStockCatalogRepository catalog = new ClasspathStockCatalogRepository();

        List<String> tickers = catalog.findAll().stream().map(Stock::ticker).toList();

        assertThat(tickers).hasSizeGreaterThanOrEqualTo(100).isSorted().doesNotHaveDuplicates()
                .contains("AAPL", "META", "MSFT", "NVDA").doesNotContain("GOVT");
        assertThat(catalog.contains("AAPL")).isTrue();
        assertThat(catalog.contains("GOVT")).isFalse();
        assertThat(catalog.contains("aapl")).isFalse();
    }

    @Test
    void shouldIgnoreBlankLinesAndCommentsWhenParsing() {
        ClasspathStockCatalogRepository catalog = catalogOf("# header\nMSFT\n\n  AAPL  \n");

        assertThat(catalog.findAll()).extracting(Stock::ticker).containsExactly("AAPL", "MSFT");
    }

    @Test
    void shouldReportOnlyTheTickersOutsideTheCatalogWhenAskedForUnknownOnes() {
        ClasspathStockCatalogRepository catalog = catalogOf("AAPL\nMSFT\n");

        assertThat(catalog.unknownOf(Set.of("AAPL", "GOVT", "ZZZZ"))).containsExactly("GOVT", "ZZZZ");
        assertThat(catalog.unknownOf(Set.of("AAPL"))).isEmpty();
    }

    @Test
    void shouldFailWhenTheCatalogRepeatsATicker() {
        assertThatThrownBy(() -> catalogOf("AAPL\nAAPL\n")).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void shouldFailWhenTheCatalogContainsGovt() {
        assertThatThrownBy(() -> catalogOf("AAPL\nGOVT\n")).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void shouldFailWhenTheCatalogIsEmpty() {
        assertThatThrownBy(() -> catalogOf("# nothing\n")).isInstanceOf(IllegalStateException.class);
    }

    private static ClasspathStockCatalogRepository catalogOf(String content) {
        return new ClasspathStockCatalogRepository(new ByteArrayResource(content.getBytes(StandardCharsets.UTF_8)));
    }
}
