package com.challenge.fintual.entrypoints.api;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.PathItem;
import io.swagger.v3.oas.models.Paths;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

/** The published paths carry the versions as the API's URLs do: {@code /api/v1/...} (api.md, "Versioning"). */
class OpenApiConfigTest {

    @Test
    void shouldPublishVersionedPathsWhenSpringdocFillsTheBareVersion() {
        PathItem investors = new PathItem();
        PathItem rebalance = new PathItem();
        OpenAPI openApi = new OpenAPI().paths(new Paths()
                .addPathItem("/api/1/investors", investors)
                .addPathItem("/api/12/portfolios/{portfolioId}/rebalance", rebalance)
                .addPathItem("/other/1/path", new PathItem()));

        new OpenApiConfig().versionedPaths().customise(openApi);

        assertThat(openApi.getPaths()).containsOnlyKeys("/api/v1/investors",
                "/api/v12/portfolios/{portfolioId}/rebalance", "/other/1/path");
        assertThat(openApi.getPaths().get("/api/v1/investors")).isSameAs(investors);
        assertThat(openApi.getPaths().get("/api/v12/portfolios/{portfolioId}/rebalance")).isSameAs(rebalance);
    }

    @Test
    void shouldLeaveTheDocumentAsIsWhenItHasNoPaths() {
        OpenAPI openApi = new OpenAPI();

        assertThatCode(() -> new OpenApiConfig().versionedPaths().customise(openApi)).doesNotThrowAnyException();
        assertThat(openApi.getPaths()).isNull();
    }
}
