package com.challenge.fintual.entrypoints.api;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Verifies research R1: with {@code spring.mvc.apiversion.use.path-segment: 1} and {@code supported: 1}
 * from {@code application.yaml}, Spring's default version parser accepts the {@code v} prefix, so
 * {@code /api/v1/...} reaches a mapping declared with {@code version = "1"}, and any other version is
 * rejected with 400. No custom {@code ApiVersioningConfig} is needed.
 */
@WebMvcTest(controllers = ApiVersioningTest.PingController.class)
@Import(ApiVersioningTest.PingController.class)
class ApiVersioningTest {

    // Field injection is the standard way to receive MockMvc in a Spring test; production code uses constructors.
    @Autowired
    private MockMvc mockMvc;

    @Test
    void shouldResolveMappingWhenPathCarriesVersionOneWithVPrefix() throws Exception {
        mockMvc.perform(get("/api/v1/ping"))
                .andExpect(status().isOk())
                .andExpect(content().string("pong"));
    }

    @Test
    void shouldReturn400WhenPathCarriesAnUnsupportedVersion() throws Exception {
        mockMvc.perform(get("/api/v2/ping"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(400));
    }

    @RestController
    static class PingController {

        @GetMapping(path = "/api/{version}/ping", version = "1")
        String ping() {
            return "pong";
        }
    }
}
