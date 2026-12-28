Feature: Investor listing
  Every investor, seeded at startup (NFR-008) or created through the API (FR-001), is listed with its investor,
  account and portfolio ids, so those ids can be used in the other endpoints (FR-013). Names are ordered ignoring
  letter case and accents, with a language-neutral collation, and equal names by id compared as text. The e2e
  application is shared by every scenario, so the listing holds investors created by other features too: these
  scenarios check inclusion and order, never an exact total.

  Scenario: Every seeded investor is listed with its ids
    Given 10 investors were seeded at startup
    When the investors are listed
    Then the response status is 200
    And every seeded investor is listed with the investor, account and portfolio ids it was seeded with

  Scenario: Created investors are listed with their ids, ordered ignoring case and accents
    Given an investor "  Zoe  " with an initial balance of "0.00"
    And an investor "Álvaro" with an initial balance of "0.00"
    And an investor "Alberto" with an initial balance of "0.00"
    And an investor "úrsula" with an initial balance of "0.00"
    And an investor "Ursula" with an initial balance of "0.00"
    When the investors are listed
    Then the response status is 200
    And each of the investors "  Zoe  ", "Álvaro", "Alberto", "úrsula" and "Ursula" is listed once with the ids its creation returned
    And the investor "  Zoe  " is listed with the name "Zoe"
    And the investor "Alberto" is listed before "Álvaro"
    And the investor "Álvaro" is listed before "  Zoe  "
    And the investors whose name compares equal to "Ursula" include "úrsula" and "Ursula", ordered by investor id

  Scenario: The whole list follows the name order, then the id order
    Given an investor "beatriz" with an initial balance of "0.00"
    And an investor "Beatriz" with an initial balance of "0.00"
    When the investors are listed
    Then the whole list is ordered by name ignoring case and accents, then by investor id

  Scenario: Every listed portfolio can be opened
    When the investors are listed
    Then every listed portfolio opens and shows the account id the listing gave

  Scenario: Repeated listings are identical
    When the investors are listed 100 times in a row
    Then every listing is identical to the first
