package com.challenge.fintual.entrypoints.api;

import io.swagger.v3.oas.models.Paths;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.regex.Pattern;

/**
 * OpenAPI document adjustments ({@code api.md}, "Documentation").
 *
 * <p>Controllers map {@code /api/{version}/...} with {@code version = "1"} (research R1), and springdoc fills the
 * {@code {version}} segment with the bare declared version, which publishes {@code /api/1/...}. The API's URLs
 * are {@code /api/v1/...} ({@code api.md}, "Versioning"; contracts/openapi.yaml), so this customizer rewrites
 * that segment and Swagger UI's "Try it out" calls the documented URLs.
 */
@Configuration(proxyBeanMethods = false)
public class OpenApiConfig {

    private static final Pattern BARE_VERSION_SEGMENT = Pattern.compile("^/api/(\\d+)/");

    @Bean
    public OpenApiCustomizer versionedPaths() {
        return openApi -> {
            if (openApi.getPaths() == null) {
                return;
            }
            Paths paths = new Paths();
            openApi.getPaths().forEach((path, item) ->
                    paths.addPathItem(BARE_VERSION_SEGMENT.matcher(path).replaceFirst("/api/v$1/"), item));
            openApi.setPaths(paths);
        };
    }
}
