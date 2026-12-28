Feature: Deposits
  A deposit adds money to the account's GOVT balance and is kept as a record with its id, account id, amount
  and timestamp (FR-012). Amounts are never truncated: one with more than two decimals is rejected (FR-005).

  Background:
    Given an investor "Ana" with an initial balance of "1000.00"

  Scenario: A deposit increases the GOVT balance
    When "250.50" is deposited into the account of "Ana"
    Then the response status is 201
    And the deposit has an id, the account of "Ana" and a timestamp
    And the deposit shows an amount of "250.50" and a balance of "1250.50"
    When the portfolio of "Ana" is viewed
    Then the portfolio shows a GOVT balance of "1250.50"

  Scenario: Trailing zeros do not count as decimals
    When "10.500" is deposited into the account of "Ana"
    Then the response status is 201
    And the deposit shows an amount of "10.50" and a balance of "1010.50"

  Scenario Outline: An invalid amount is rejected, never truncated
    When "<amount>" is deposited into the account of "Ana"
    Then the response status is 400
    When the portfolio of "Ana" is viewed
    Then the portfolio shows a GOVT balance of "1000.00"

    Examples:
      | amount |
      | 0      |
      | -5.00  |
      | 10.555 |

  Scenario: A deposit into an unknown account is not found
    When "10.00" is deposited into the account "00000000-0000-0000-0000-000000000000"
    Then the response status is 404

  Scenario: A retried deposit is recorded twice
    When "100.00" is deposited into the account of "Ana"
    And "100.00" is deposited into the account of "Ana"
    Then the two deposits have different ids
    And the deposit shows an amount of "100.00" and a balance of "1200.00"
    When the portfolio of "Ana" is viewed
    Then the portfolio shows a GOVT balance of "1200.00"
