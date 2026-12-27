Feature: Investor creation
  An investor is created with a name and an initial balance, and immediately gets one account holding that
  money in GOVT and one empty portfolio (FR-001, FR-002, FR-003). Amounts are shown with two decimals (SC-005).

  Scenario: An investor gets an account and an empty portfolio
    When the investor "Ana" is created with an initial balance of "1000.00"
    Then the response status is 201
    And the response holds three different ids: investor, account and portfolio
    When the portfolio of "Ana" is viewed
    Then the response status is 200
    And the portfolio has no holdings
    And the portfolio shows a GOVT balance of "1000.00"

  Scenario: An initial balance without decimals is shown with two
    When the investor "Bruno" is created with an initial balance of "1000"
    Then the response status is 201
    When the portfolio of "Bruno" is viewed
    Then the portfolio shows a GOVT balance of "1000.00"

  Scenario: An investor may start with no money
    When the investor "Carla" is created with an initial balance of "0.00"
    Then the response status is 201
    When the portfolio of "Carla" is viewed
    Then the portfolio has no holdings
    And the portfolio shows a GOVT balance of "0.00"

  Scenario Outline: An invalid investor is rejected
    When an investor is created with the body:
      """
      <body>
      """
    Then the response status is 400

    Examples:
      | body                                            |
      | {"initialBalance": 1000.00}                     |
      | {"name": "  ", "initialBalance": 1000.00}       |
      | {"name": "Ana", "initialBalance": -1.00}        |
      | {"name": "Ana", "initialBalance": 10.555}       |
      | {"name": "Ana"}                                 |

  Scenario: An unknown portfolio is not found
    When a GET request is sent to "/api/v1/portfolios/00000000-0000-0000-0000-000000000000"
    Then the response status is 404
