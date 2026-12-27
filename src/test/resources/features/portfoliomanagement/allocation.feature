Feature: Target allocation
  An investor sets the target allocation of their portfolio, which replaces any previous one as a whole and
  never changes the holdings or the GOVT balance (FR-011). An invalid allocation is rejected and the previous
  one stays in force. Every e2e stock costs 100.00 unless a variation is set.

  Scenario: An allocation is accepted and the holdings and balance do not change
    Given an investor "Ana" with an initial balance of "1000.00"
    And "Ana" places a "FILL_OR_KILL" buy of 2 "GOOGL"
    When the allocation of "Ana" is set to:
      | ticker | weight |
      | META   | 40.00  |
      | AAPL   | 60     |
    Then the response status is 200
    And the allocation is stored with:
      | ticker | weight |
      | META   | 40.00  |
      | AAPL   | 60.00  |
    When the portfolio of "Ana" is viewed
    Then the portfolio holds 2 "GOOGL"
    And the portfolio shows a GOVT balance of "800.00"

  Scenario: A new allocation replaces the previous one as a whole
    Given an investor "Ana" with an initial balance of "1000.00"
    And "Ana" places a "FILL_OR_KILL" buy of 1 "BKNG"
    And the allocation of "Ana" is set to:
      | ticker | weight |
      | META   | 50.00  |
      | AAPL   | 50.00  |
    When the allocation of "Ana" is set to:
      | ticker | weight |
      | BKNG   | 100.00 |
    Then the response status is 200
    When the rebalance of "Ana" is requested
    Then the response status is 200
    And the rebalance suggests nothing

  Scenario Outline: An invalid allocation is rejected and the previous one stays in force
    Given an investor "Ana" with an initial balance of "1000.00"
    And "Ana" places a "FILL_OR_KILL" buy of 1 "AVGO"
    And the allocation of "Ana" is set to:
      | ticker | weight |
      | AVGO   | 100.00 |
    And the response status is 200
    When the allocation of "Ana" is set to:
      | ticker     | weight     |
      | <ticker 1> | <weight 1> |
      | <ticker 2> | <weight 2> |
    Then the response status is 422
    When the rebalance of "Ana" is requested
    Then the response status is 200
    And the rebalance suggests nothing

    Examples:
      | ticker 1 | weight 1 | ticker 2 | weight 2 |
      | AVGO     | 40.00    | META     | 59.99    |
      | AVGO     | 40.00    | META     | 60.01    |
      | AVGO     | 0        | META     | 100.00   |
      | AVGO     | -10.00   | META     | 110.00   |
      | AVGO     | 40.005   | META     | 59.995   |
      | AVGO     | 40.00    | NOPE     | 60.00    |
      | AVGO     | 40.00    | GOVT     | 60.00    |
      | AVGO     | 40.00    | AVGO     | 60.00    |

  Scenario: A rebalance without an allocation is rejected
    Given an investor "Ana" with an initial balance of "1000.00"
    When the rebalance of "Ana" is requested
    Then the response status is 422
