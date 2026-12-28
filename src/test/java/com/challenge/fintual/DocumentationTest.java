package com.challenge.fintual;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * NFR-005 (research R15): the service is documented with C4 diagrams in Mermaid under
 * {@code docs/diagrams/mermaid/}, each with an editable draw.io version of the same name under
 * {@code docs/diagrams/drawio/}. Maven runs tests from the project root.
 */
class DocumentationTest {

    private static final Path DIAGRAMS = Path.of("docs", "diagrams");

    @ParameterizedTest
    @CsvSource({
            "c4-1-context, C4Context",
            "c4-2-container, C4Container",
            "c4-3-components-investors, C4Component",
            "c4-3-components-accounts, C4Component",
            "c4-3-components-portfoliomanagement, C4Component",
            "c4-3-components-marketdata, C4Component",
            "dynamic-buy-order, sequenceDiagram",
            "dynamic-rebalance, sequenceDiagram"
    })
    void shouldHaveMermaidAndDrawioDiagramWhenTheViewIsRequired(String name, String diagramType) throws IOException {
        Path markdown = DIAGRAMS.resolve("mermaid").resolve(name + ".md");
        Path drawio = DIAGRAMS.resolve("drawio").resolve(name + ".drawio");

        assertThat(markdown).exists();
        assertThat(Files.readString(markdown)).contains("```mermaid\n" + diagramType + "\n");
        assertThat(drawio).exists();
        assertThat(Files.readString(drawio)).startsWith("<mxfile").contains("<mxGraphModel");
    }
}
