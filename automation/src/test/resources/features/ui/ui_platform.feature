@ui
Feature: Integrated platform screens

  @gmp @severity=critical
  Scenario: A received lot can be issued only after inspection and release
    Given I am logged in as "admin" with password "admin123"
    And I open the "Materials PMC" tab
    When I receive 250 of material "MAT-002 - Blister Foil" from supplier "SUP-001 - Demo Supplier"
    Then the lot cannot be issued
    When the lot passes inspection and is released
    Then the lot can be issued

  # No scenario gives BATCH-DEMO-002 a FINAL QA review, so it always stays blocked
  @gmp @severity=critical @negative
  Scenario: The batch record shows why a batch cannot be released
    Given I am logged in as "qa_user" with password "qa123"
    And I open the "Batch Record" tab
    When I open the batch record of "BATCH-DEMO-002"
    Then the release check "BATCH_STATUS" is "PASS"
    And the release check "QA_REVIEW" is "FAIL"
    And the batch cannot be released

  @gmp @severity=critical
  Scenario: A line clearance needs a second person
    Given I am logged in as "admin" with password "admin123"
    And I open the "Line Clearance" tab
    When I clear "LINE-02 - Packaging Line 02" for batch "BATCH-DEMO-002"
    And I approve the newest line clearance
    Then I see the notice "A second person must decide"
    When I log out
    Given I am logged in as "qa_user" with password "qa123"
    And I open the "Line Clearance" tab
    When I approve the newest line clearance
    Then I see the notice "Line clearance approved and signed"
