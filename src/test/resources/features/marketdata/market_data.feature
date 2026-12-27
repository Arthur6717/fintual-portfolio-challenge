Feature: Market Data
  The shared market simulation: stock catalog, current and last close prices for several tickers in one
  call, and units available per stock (FR-006, FR-008, FR-009, FR-010). Market Data has no REST endpoint,
  so these steps call its inbound ports inside the running application (research R13).
  Every ticker of the e2e price history closes at 100.00 on its last day.

  Scenario: The catalog holds the NASDAQ-100 stocks and never GOVT
    When the stock catalog is listed
    Then the catalog contains the tickers:
      | AAPL |
      | META |
      | MSFT |
    And the catalog does not contain "GOVT"

  Scenario: Current prices of several tickers come back together
    Given the price variations are:
      | ticker | variation |
      | AAPL   | 10.00     |
      | META   | -20.00    |
      | MSFT   | 0.00      |
    When the current prices of "AAPL, META, MSFT" are requested
    Then the prices are:
      | ticker | price  |
      | AAPL   | 110.00 |
      | META   | 80.00  |
      | MSFT   | 100.00 |

  Scenario: Current prices are rejected when a ticker is not a stock
    When the current prices of "AAPL, GOVT" are requested
    Then the request is rejected because "GOVT" is not a known stock

  Scenario: Last close prices are the most recent entry of each history
    When the last close prices of "AAPL, NVDA" are requested
    Then the prices are:
      | ticker | price  |
      | AAPL   | 100.00 |
      | NVDA   | 100.00 |

  Scenario: Reserved units come out of the market and return when released
    Given the available units of "NVDA" are noted
    When 30 units of "NVDA" are reserved all or nothing
    Then 30 units are reserved
    And the available units of "NVDA" are 30 fewer than noted
    When 30 units of "NVDA" are returned
    Then the available units of "NVDA" are as noted

  Scenario: An all-or-nothing reservation beyond the available units reserves nothing
    Given the available units of "AMD" are noted
    When all the noted units of "AMD" plus 1 are reserved all or nothing
    Then 0 units are reserved
    And the available units of "AMD" are as noted

  Scenario: An up-to reservation takes only the units available
    Given the available units of "INTC" are noted
    When all the noted units of "INTC" plus 1 are reserved up to what is available
    Then all the noted units are reserved
    And the available units of "INTC" are 0
    When the reserved units of "INTC" are returned
    Then the available units of "INTC" are as noted
