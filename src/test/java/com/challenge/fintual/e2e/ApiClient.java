package com.challenge.fintual.e2e;

import io.cucumber.spring.ScenarioScope;
import org.springframework.core.env.Environment;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.util.Objects;

/**
 * Shared HTTP helper for the step definitions, bound to the random port of the running application.
 *
 * <p>It is scenario scoped: every scenario gets a fresh instance, and the step classes of one
 * scenario share it, so a {@code When} step in one class can be checked by a {@code Then} step in
 * another through {@link #lastResponse()}. Error statuses (4xx, 5xx) are returned, never thrown,
 * because the scenarios assert on them.
 */
@ScenarioScope
public class ApiClient {

    private final Environment environment;
    private final JsonMapper jsonMapper;
    private RestClient restClient;
    private Response lastResponse;

    public ApiClient(Environment environment, JsonMapper jsonMapper) {
        this.environment = environment;
        this.jsonMapper = jsonMapper;
    }

    public Response get(String path) {
        return exchange(HttpMethod.GET, path, null);
    }

    public Response post(String path, Object body) {
        return exchange(HttpMethod.POST, path, body);
    }

    public Response put(String path, Object body) {
        return exchange(HttpMethod.PUT, path, body);
    }

    /**
     * The response of the last request sent in this scenario.
     *
     * @throws IllegalStateException if no request was sent yet
     */
    public Response lastResponse() {
        if (lastResponse == null) {
            throw new IllegalStateException("No request was sent in this scenario");
        }
        return lastResponse;
    }

    private Response exchange(HttpMethod method, String path, Object body) {
        RestClient.RequestBodySpec request = client().method(method).uri(path);
        if (body != null) {
            request.contentType(MediaType.APPLICATION_JSON).body(body);
        }
        lastResponse = request.exchange((req, res) -> new Response(
                res.getStatusCode().value(),
                new String(res.getBody().readAllBytes()),
                jsonMapper));
        return lastResponse;
    }

    // The port is known only once the web server has started, after the beans are created,
    // so it is read on first use rather than in the constructor.
    private RestClient client() {
        if (restClient == null) {
            String port = Objects.requireNonNull(environment.getProperty("local.server.port"),
                    "local.server.port is not set: is the web server running?");
            restClient = RestClient.builder().baseUrl("http://localhost:" + port).build();
        }
        return restClient;
    }

    /**
     * A received HTTP response: its status and raw body, with the body parsed as JSON on demand.
     */
    public record Response(int status, String body, JsonMapper jsonMapper) {

        public JsonNode json() {
            return jsonMapper.readTree(body);
        }
    }
}
