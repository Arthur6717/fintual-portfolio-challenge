package com.challenge.fintual.e2e;

import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Steps shared by every feature: raw HTTP requests and checks on the last response.
 */
public class CommonSteps {

    private final ApiClient apiClient;

    public CommonSteps(ApiClient apiClient) {
        this.apiClient = apiClient;
    }

    @When("a GET request is sent to {string}")
    public void aGetRequestIsSentTo(String path) {
        apiClient.get(path);
    }

    @Then("the response status is {int}")
    public void theResponseStatusIs(int status) {
        ApiClient.Response response = apiClient.lastResponse();
        assertThat(response.status())
                .as("status of the last response, body: %s", response.body())
                .isEqualTo(status);
    }

    @Then("the OpenAPI document lists the path {string}")
    public void theOpenApiDocumentListsThePath(String path) {
        assertThat(apiClient.lastResponse().json().path("paths").has(path))
                .as("OpenAPI paths: %s", apiClient.lastResponse().json().path("paths").propertyNames())
                .isTrue();
    }
}
