package com.challenge.fintual.entrypoints.api;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.challenge.fintual.shared.domain.exceptions.DomainException;
import com.challenge.fintual.shared.domain.exceptions.NotFoundException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Checks the mapping of each kind of exception to its {@code ProblemDetail} (research R9), through a
 * test-only controller. Being nested in a test class, that controller is skipped by component scanning in
 * every other test context, so it is registered here through {@link Import}.
 *
 * <p>It also checks that the 400s Spring detects before a controller runs are each logged once at INFO, with
 * method, path and reason and never the body (SC-010, NFR-007).
 */
@WebMvcTest(controllers = ApiExceptionHandlerTest.ThrowingController.class)
@Import(ApiExceptionHandlerTest.ThrowingController.class)
class ApiExceptionHandlerTest {

    private static final String PROBLEM_JSON = MediaType.APPLICATION_PROBLEM_JSON_VALUE;

    // Field injection is the standard way to receive MockMvc in a Spring test; production code uses constructors.
    @Autowired
    private MockMvc mockMvc;

    private final ListAppender<ILoggingEvent> appender = new ListAppender<>();
    private final Logger logger = (Logger) LoggerFactory.getLogger(ApiExceptionHandler.class);

    @BeforeEach
    void captureLogs() {
        appender.start();
        logger.addAppender(appender);
    }

    @AfterEach
    void releaseLogs() {
        logger.detachAppender(appender);
        appender.stop();
    }

    @Test
    void shouldReturn400WhenRequestCheckFails() throws Exception {
        expectProblem(mockMvc.perform(get("/api/v1/test/invalid")), 400)
                .andExpect(jsonPath("$.detail").value("quantity must be a positive whole number"));
    }

    @Test
    void shouldReturn400WhenJsonIsUnreadable() throws Exception {
        expectProblem(mockMvc.perform(post("/api/v1/test/body")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{ not json")), 400);
    }

    @Test
    void shouldReturn400WhenBodyIsMissing() throws Exception {
        expectProblem(mockMvc.perform(post("/api/v1/test/body").contentType(MediaType.APPLICATION_JSON)), 400);
    }

    @Test
    void shouldReturn400WhenPathIdIsNotAUuid() throws Exception {
        expectProblem(mockMvc.perform(get("/api/v1/test/items/not-a-uuid")), 400);
    }

    @Test
    void shouldReturn400WhenApiVersionIsUnsupported() throws Exception {
        expectProblem(mockMvc.perform(get("/api/v2/test/invalid")), 400);
    }

    @Test
    void shouldLogOneInfoEntryWithoutTheBodyWhenJsonIsUnreadable() throws Exception {
        mockMvc.perform(post("/api/v1/test/body").contentType(MediaType.APPLICATION_JSON)
                .content("{ \"value\": \"secret-body-value\" not json"));

        assertThat(singleInfoMessage()).contains("Request rejected", "method=POST", "path=/api/v1/test/body",
                "status=400", "reason=").doesNotContain("secret-body-value");
    }

    @Test
    void shouldLogOneInfoEntryWhenBodyIsMissing() throws Exception {
        mockMvc.perform(post("/api/v1/test/body").contentType(MediaType.APPLICATION_JSON));

        assertThat(singleInfoMessage()).contains("Request rejected", "method=POST", "path=/api/v1/test/body",
                "status=400", "reason=");
    }

    @Test
    void shouldLogOneInfoEntryWithThePathWhenPathIdIsNotAUuid() throws Exception {
        mockMvc.perform(get("/api/v1/test/items/not-a-uuid"));

        assertThat(singleInfoMessage()).contains("Request rejected", "method=GET",
                "path=/api/v1/test/items/not-a-uuid", "status=400", "reason=");
    }

    @Test
    void shouldLogOneInfoEntryWhenApiVersionIsUnsupported() throws Exception {
        mockMvc.perform(get("/api/v2/test/invalid"));

        assertThat(singleInfoMessage()).contains("Request rejected", "method=GET", "path=/api/v2/test/invalid",
                "status=400", "reason=");
    }

    @Test
    void shouldReturn404WhenNotFoundExceptionIsThrown() throws Exception {
        expectProblem(mockMvc.perform(get("/api/v1/test/not-found")), 404)
                .andExpect(jsonPath("$.detail").value("Portfolio not found"));
    }

    @Test
    void shouldReturn422WhenDomainExceptionIsThrown() throws Exception {
        expectProblem(mockMvc.perform(get("/api/v1/test/domain")), 422)
                .andExpect(jsonPath("$.detail").value("Insufficient funds"));
    }

    @Test
    void shouldReturn500WithoutStackTraceWhenUnexpectedExceptionIsThrown() throws Exception {
        expectProblem(mockMvc.perform(get("/api/v1/test/unexpected")), 500)
                .andExpect(jsonPath("$.detail").value(ApiExceptionHandler.UNEXPECTED_ERROR_DETAIL))
                .andExpect(content().string(not(containsString("secret internal state"))))
                .andExpect(content().string(not(containsString("trace"))))
                .andExpect(content().string(not(containsString("at com.challenge"))));
    }

    /** The only INFO entry the handler logged. */
    private String singleInfoMessage() {
        List<String> info = appender.list.stream()
                .filter(event -> event.getLevel() == Level.INFO)
                .map(ILoggingEvent::getFormattedMessage)
                .toList();
        assertThat(info).hasSize(1);
        return info.getFirst();
    }

    private static ResultActions expectProblem(ResultActions result, int status) throws Exception {
        return result
                .andExpect(status().is(status))
                .andExpect(content().contentTypeCompatibleWith(PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(status))
                .andExpect(jsonPath("$.title").exists());
    }

    record Body(String value) {
    }

    static final class TestDomainException extends DomainException {
        TestDomainException(String message) {
            super(message);
        }
    }

    @RestController
    static class ThrowingController {

        @GetMapping(path = "/api/{version}/test/invalid", version = "1")
        String invalid() {
            throw new InvalidRequestException("quantity must be a positive whole number");
        }

        @PostMapping(path = "/api/{version}/test/body", version = "1")
        String body(@RequestBody Body body) {
            return body.value();
        }

        @GetMapping(path = "/api/{version}/test/items/{id}", version = "1")
        String item(@PathVariable UUID id) {
            return id.toString();
        }

        @GetMapping(path = "/api/{version}/test/not-found", version = "1")
        String notFound() {
            throw new NotFoundException("Portfolio not found");
        }

        @GetMapping(path = "/api/{version}/test/domain", version = "1")
        String domain() {
            throw new TestDomainException("Insufficient funds");
        }

        @GetMapping(path = "/api/{version}/test/unexpected", version = "1")
        String unexpected() {
            throw new IllegalStateException("secret internal state");
        }
    }
}
