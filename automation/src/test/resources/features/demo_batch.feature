Feature: Demo batch
  One click makes a batch from the packaging order to the release, through the same rules as the screens.

  Background:
    Given the QMS API is running

  @gmp @severity=critical @regression
  Scenario: A released demo batch has a complete record
    When I POST "/api/demo/batch" with body:
      """
      {"release":true}
      """
    Then the HTTP status is 201
    And the response field "status" equals "RELEASED"
    And I capture the response field "batchId" as "batchId"
    When I GET "/api/batch-records/{{batchId}}"
    Then the response field "batch.batchStatus" equals "RELEASED"
    And the response field "lotClosing.yieldPercent" equals the number "98.31"
    And the response field "lotClosing.variance" equals the number "0"
    And the response field "shippers.goodShippers" equals the number "97"
    And the response field "labels.pallets.sum { it.units }" equals the number "13960"
    And the response field "materialReconciliations.size()" equals the number "3"
    And the response field "handovers[0].status" equals "ACCEPTED"
    And the response field "deviations[0].status" equals "CLOSED"
    And the response field "crew.size()" equals the number "4"
    And the response field "cleanings[0].status" equals "VERIFIED"
    And the response field "inProcessChecks.size()" equals the number "3"
    # signed by the demo people only, never in the name of a real user
    And the response field "signatures.findAll { !it.fullName.startsWith('Demo ') }.size()" equals the number "0"
    And the list field "signatures.actionType" contains "RELEASE"
    When I GET "/api/users"
    Then the response field "find { it.username == 'demo.qa' }.status" equals "INACTIVE"

  @gmp @severity=critical @regression
  Scenario: The presenter releases the second demo of the day
    When I POST "/api/demo/batch" with body:
      """
      {"release":false}
      """
    Then the HTTP status is 201
    And the response field "status" equals "QA_REVIEW"
    And I capture the response field "batchId" as "batchId"
    When I GET "/api/batch-records/{{batchId}}"
    Then the response field "readiness.ready" equals "true"
    When I POST "/api/batch-records/{{batchId}}/release" with body:
      """
      {"reason":"Shown in the presentation"}
      """
    Then the HTTP status is 200
    And the response field "batch.batchStatus" equals "RELEASED"

  @severity=critical @negative
  Scenario: Only an administrator makes a demo batch
    Given I use the API as "qa_user" with password "qa123"
    When I POST "/api/demo/batch" with body:
      """
      {"release":true}
      """
    Then the HTTP status is 403
