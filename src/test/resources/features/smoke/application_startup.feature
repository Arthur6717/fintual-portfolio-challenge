Feature: Application startup
  The e2e harness starts the whole application on a random port with the e2e profile.

  Scenario: The OpenAPI document is served
    When a GET request is sent to "/v3/api-docs"
    Then the response status is 200
