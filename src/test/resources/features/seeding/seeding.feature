Feature: Startup data seeding
  Every start creates simulated investors with balances, holdings and target allocations, through the same
  inbound ports as the API (NFR-008, research R11). Holdings are assigned directly: their units are reserved in
  Market Data, but no price is fetched and no balance is decreased. The e2e profile sets the random seed 42,
  so the seeded data is repeatable; the expected values come from what the seeder sent. The first scenario
  checks the seeded portfolios untouched, so the last one, which changes a seeded portfolio, stays last.

  Scenario: The configured investors are seeded with balances, holdings and allocations
    Then 10 investors were seeded at startup
    And every seeded investor has between 2 and 5 holdings of 1 to 5 units and a balance between "10000.00" and "100000.00"
    And every seeded portfolio shows its seeded holdings and its initial balance untouched
    And every seeded allocation holds the held tickers plus one not held, with equal weights and the remainder on the last, adding up to "100.00"
    And every seeded portfolio can be rebalanced

  Scenario: Seeded holdings come out of the units available in the market
    Then right after the seeding, each stock's available units were its maximum minus the units seeded

  Scenario: A seeded investor deposits, buys, sells, changes the allocation and rebalances like any other
    Given the seeded investor 10 is known as "Sam"
    And the available units of "PANW" are noted
    When "1000.00" is deposited into the account of "Sam"
    Then the response status is 201
    And the portfolio of "Sam" shows its seeded balance plus "1000.00"
    When "Sam" places a "FILL_OR_KILL" buy of 3 "PANW"
    Then the response status is 201
    And the order is "FILLED" with 3 of 3 executed
    And the available units of "PANW" are 3 fewer than noted
    And the portfolio of "Sam" holds its seeded quantity of "PANW" plus 3
    And the portfolio of "Sam" shows its seeded balance plus "700.00"
    When "Sam" places a sell of 1 "PANW"
    Then the response status is 201
    And the portfolio of "Sam" holds its seeded quantity of "PANW" plus 2
    And the portfolio of "Sam" shows its seeded balance plus "800.00"
    When the allocation of "Sam" is set to:
      | ticker | weight |
      | PANW   | 100.00 |
    Then the allocation is stored with:
      | ticker | weight |
      | PANW   | 100.00 |
    When the rebalance of "Sam" is requested
    Then the rebalance values every share held by "Sam" at "100.00"
