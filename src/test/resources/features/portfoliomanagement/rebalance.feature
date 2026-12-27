Feature: Rebalance
  The rebalance is a read-only report of what to sell and what to buy so the portfolio matches its target
  allocation, sells first; GOVT is never part of it (FR-007). Every e2e stock closed at 100.00 on its last day;
  with no variation set, its current price is also 100.00. Each scenario uses its own tickers, because units
  are shared by every scenario.

  Scenario: The excess is sold and the missing stock is bought, and nothing changes
    Given an investor "Ana" with an initial balance of "2000.00"
    And "Ana" places a "FILL_OR_KILL" buy of 10 "TSLA"
    And the allocation of "Ana" is set to:
      | ticker | weight |
      | TSLA   | 50.00  |
      | NFLX   | 50.00  |
    And the portfolio of "Ana" is noted
    And the available units of "TSLA" are noted
    When the rebalance of "Ana" is requested
    Then the response status is 200
    And the rebalance shows an invested value of "1000.00"
    And the rebalance suggests:
      | ticker | action | quantity | amount | dropPercent | level  |
      | TSLA   | SELL   | 5        | 500.00 | 0.00        | NORMAL |
      | NFLX   | BUY    | 5        | 500.00 | 0.00        | NORMAL |
    And the portfolio of "Ana" is as noted
    And the available units of "TSLA" are as noted

  Scenario: Weights exactly at the tolerance band suggest nothing
    Given an investor "Ana" with an initial balance of "2000.00"
    And "Ana" places a "FILL_OR_KILL" buy of 11 "CSCO"
    And "Ana" places a "FILL_OR_KILL" buy of 9 "QCOM"
    And the allocation of "Ana" is set to:
      | ticker | weight |
      | CSCO   | 50.00  |
      | QCOM   | 50.00  |
    When the rebalance of "Ana" is requested
    Then the response status is 200
    And the rebalance shows an invested value of "2000.00"
    And the rebalance suggests nothing

  Scenario: A moderate drop turns the sell into HOLD and keeps the buy
    Given an investor "Ana" with an initial balance of "2000.00"
    And "Ana" places a "FILL_OR_KILL" buy of 10 "TXN"
    And the allocation of "Ana" is set to:
      | ticker | weight |
      | TXN    | 50.00  |
      | AMGN   | 50.00  |
    And the price variations are:
      | ticker | variation |
      | TXN    | -10.00    |
      | AMGN   | -10.00    |
    When the rebalance of "Ana" is requested
    Then the rebalance shows an invested value of "900.00"
    And the rebalance suggests:
      | ticker | action | quantity | amount | dropPercent | level    |
      | AMGN   | BUY    | 5        | 450.00 | 10.00       | MODERATE |
      | TXN    | HOLD   | 0        | 0.00   | 10.00       | MODERATE |

  Scenario: A severe drop turns both into HOLD
    Given an investor "Ana" with an initial balance of "2000.00"
    And "Ana" places a "FILL_OR_KILL" buy of 10 "HON"
    And the allocation of "Ana" is set to:
      | ticker | weight |
      | HON    | 50.00  |
      | SBUX   | 50.00  |
    And the price variations are:
      | ticker | variation |
      | HON    | -15.00    |
      | SBUX   | -15.00    |
    When the rebalance of "Ana" is requested
    Then the rebalance suggests:
      | ticker | action | quantity | amount | dropPercent | level  |
      | HON    | HOLD   | 0        | 0.00   | 15.00       | SEVERE |
      | SBUX   | HOLD   | 0        | 0.00   | 15.00       | SEVERE |

  Scenario: An extreme drop turns both into REVIEW
    Given an investor "Ana" with an initial balance of "2000.00"
    And "Ana" places a "FILL_OR_KILL" buy of 10 "INTU"
    And the allocation of "Ana" is set to:
      | ticker | weight |
      | INTU   | 50.00  |
      | ISRG   | 50.00  |
    And the price variations are:
      | ticker | variation |
      | INTU   | -25.00    |
      | ISRG   | -25.00    |
    When the rebalance of "Ana" is requested
    Then the rebalance shows an invested value of "750.00"
    And the rebalance suggests:
      | ticker | action | quantity | amount | dropPercent | level   |
      | INTU   | REVIEW | 0        | 0.00   | 25.00       | EXTREME |
      | ISRG   | REVIEW | 0        | 0.00   | 25.00       | EXTREME |

  Scenario: An empty portfolio gets an empty report
    Given an investor "Ana" with an initial balance of "1000.00"
    And the allocation of "Ana" is set to:
      | ticker | weight |
      | ADP    | 100.00 |
    When the rebalance of "Ana" is requested
    Then the response status is 200
    And the rebalance shows an invested value of "0.00"
    And the rebalance suggests nothing
