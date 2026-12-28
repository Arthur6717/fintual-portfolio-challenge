Feature: Application startup
  The e2e harness starts the whole application on a random port with the e2e profile.

  Scenario: The OpenAPI document is served
    When a GET request is sent to "/v3/api-docs"
    Then the response status is 200
    And the OpenAPI document lists the path "/api/v1/investors"
    And the OpenAPI document lists the path "/api/v1/accounts/{accountId}/deposits"
    And the OpenAPI document lists the path "/api/v1/portfolios/{portfolioId}"
    And the OpenAPI document lists the path "/api/v1/portfolios/{portfolioId}/orders"
    And the OpenAPI document lists the path "/api/v1/portfolios/{portfolioId}/allocation"
    And the OpenAPI document lists the path "/api/v1/portfolios/{portfolioId}/rebalance"
