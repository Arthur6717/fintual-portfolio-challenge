Feature: Buy and sell orders
  An investor buys stocks with the money held in GOVT and sells them back into GOVT (FR-003, FR-004, FR-010).
  A FILL_OR_KILL buy fills completely or is cancelled; an IMMEDIATE_OR_CANCEL buy takes what is available.
  Every ticker of the e2e price history closes at 100.00 on its last day, and with no variation set its
  current price is 100.00. Units are shared by every scenario, so each scenario uses its own tickers and
  checks units relative to what it noted.

  Scenario: Money deposited is spent on a buy and the portfolio shows the result
    Given an investor "Ana" with an initial balance of "0.00"
    And the available units of "AAPL" are noted
    When "1000.00" is deposited into the account of "Ana"
    And "Ana" places a "FILL_OR_KILL" buy of 5 "AAPL"
    Then the response status is 201
    And the order is "FILLED" with 5 of 5 executed
    And the order has a price of "100.00" and an amount of "500.00"
    And the available units of "AAPL" are 5 fewer than noted
    When the portfolio of "Ana" is viewed
    Then the portfolio holds 5 "AAPL"
    And the portfolio shows a GOVT balance of "500.00"

  Scenario: A sale credits GOVT at the current price and gives the units back
    Given an investor "Ana" with an initial balance of "1000.00"
    And the available units of "MSFT" are noted
    And "Ana" places a "FILL_OR_KILL" buy of 5 "MSFT"
    And the price variations are:
      | ticker | variation |
      | MSFT   | 20.00     |
    When "Ana" places a sell of 2 "MSFT"
    Then the response status is 201
    And the order is "FILLED" with 2 of 2 executed
    And the order has a price of "120.00" and an amount of "240.00"
    And the available units of "MSFT" are 3 fewer than noted
    When the portfolio of "Ana" is viewed
    Then the portfolio holds 3 "MSFT"
    And the portfolio shows a GOVT balance of "740.00"

  Scenario: A FILL_OR_KILL buy is cancelled when another investor left too few units
    Given an investor "Ana" with an initial balance of "1000.00"
    And an investor "Bob" with an initial balance of "10000.00"
    And "Bob" buys all but 3 of the available units of "COST"
    When "Ana" places a "FILL_OR_KILL" buy of 5 "COST"
    Then the response status is 201
    And the order is "CANCELLED" with 0 of 5 executed
    And the order has a price of "100.00" and an amount of "0.00"
    And the available units of "COST" are 3
    When the portfolio of "Ana" is viewed
    Then the portfolio has no holdings
    And the portfolio shows a GOVT balance of "1000.00"

  Scenario: An IMMEDIATE_OR_CANCEL buy takes only the units another investor left
    Given an investor "Ana" with an initial balance of "1000.00"
    And an investor "Bob" with an initial balance of "10000.00"
    And "Bob" buys all but 3 of the available units of "PEP"
    When "Ana" places a "IMMEDIATE_OR_CANCEL" buy of 5 "PEP"
    Then the response status is 201
    And the order is "PARTIALLY_FILLED" with 3 of 5 executed
    And the order has a price of "100.00" and an amount of "300.00"
    And the available units of "PEP" are 0
    When the portfolio of "Ana" is viewed
    Then the portfolio holds 3 "PEP"
    And the portfolio shows a GOVT balance of "700.00"

  Scenario: Selling more than held is rejected and nothing changes
    Given an investor "Ana" with an initial balance of "1000.00"
    And "Ana" places a "FILL_OR_KILL" buy of 5 "AMZN"
    When "Ana" places a sell of 6 "AMZN"
    Then the response status is 422
    When the portfolio of "Ana" is viewed
    Then the portfolio holds 5 "AMZN"
    And the portfolio shows a GOVT balance of "500.00"

  Scenario: A buy that costs more than the balance is rejected
    Given an investor "Ana" with an initial balance of "250.00"
    When "Ana" places a "FILL_OR_KILL" buy of 3 "ADBE"
    Then the response status is 422
    When the portfolio of "Ana" is viewed
    Then the portfolio has no holdings
    And the portfolio shows a GOVT balance of "250.00"

  Scenario: GOVT cannot be bought
    Given an investor "Ana" with an initial balance of "1000.00"
    When "Ana" places a "FILL_OR_KILL" buy of 1 "GOVT"
    Then the response status is 422
