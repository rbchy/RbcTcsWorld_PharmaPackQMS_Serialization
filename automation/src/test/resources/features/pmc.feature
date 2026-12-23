Feature: Packaging material control (PMC)
  Receiving, quarantine, inspection, QA release, issue, return and reconciliation of a material lot.

  Background:
    Given the QMS API is running
    When I POST "/api/pmc/lots" with body:
      """
      {"materialId":2,"supplierId":1,"lotNumber":"FOIL-{{ts}}","quantity":1000,"expiryDate":"2030-12-31"}
      """
    Then the HTTP status is 201
    And the response field "status" equals "QUARANTINE"
    And I capture the response field "id" as "lotId"
    When I POST "/api/batches" with body:
      """
      {"batchNumber":"PMC-{{ts}}","productId":1,"lotSize":500,"manufacturingDate":"2026-09-01","expiryDate":"2028-09-01"}
      """
    Then the HTTP status is 201
    And I capture the response field "id" as "batchId"

  @gmp @severity=critical @regression
  Scenario: A lot goes from quarantine to a reconciled issue
    When I POST "/api/pmc/lots/{{lotId}}/inspections" with body:
      """
      {"sampleSize":20,"defectsFound":0,"coaVerified":true,"result":"PASS"}
      """
    Then the HTTP status is 201
    When I POST "/api/pmc/lots/{{lotId}}/disposition" with body:
      """
      {"decision":"RELEASE","reason":"Meets specification"}
      """
    Then the HTTP status is 200
    And the response field "status" equals "RELEASED"
    When I POST "/api/pmc/lots/{{lotId}}/issue" with body:
      """
      {"batchId":{{batchId}},"quantity":600}
      """
    Then the HTTP status is 201
    When I POST "/api/pmc/lots/{{lotId}}/return" with body:
      """
      {"batchId":{{batchId}},"quantity":100}
      """
    Then the HTTP status is 201
    When I POST "/api/pmc/lots/{{lotId}}/reconcile" with body:
      """
      {"batchId":{{batchId}},"usedQuantity":490,"rejectedQuantity":9}
      """
    Then the HTTP status is 200
    And the response field "status" equals "INVESTIGATION_REQUIRED"
    And the response field "variance" equals the number "1"
    When I POST "/api/pmc/lots/{{lotId}}/reconcile" with body:
      """
      {"batchId":{{batchId}},"usedQuantity":490,"rejectedQuantity":10}
      """
    Then the response field "status" equals "RECONCILED"
    When I GET "/api/pmc/transactions?batchId={{batchId}}"
    Then the response is a list of at least 2 items
    And the list field "type" contains "RETURN"

  @gmp @severity=critical @negative
  Scenario: A quarantined lot cannot be issued or released without inspection
    When I POST "/api/pmc/lots/{{lotId}}/issue" with body:
      """
      {"batchId":{{batchId}},"quantity":1}
      """
    Then the HTTP status is 409
    When I POST "/api/pmc/lots/{{lotId}}/disposition" with body:
      """
      {"decision":"RELEASE","reason":"Skipping inspection"}
      """
    Then the HTTP status is 409

  @gmp @severity=critical @negative
  Scenario: An operator cannot decide on a quarantined lot
    Given I use the API as "operator" with password "operator123"
    When I POST "/api/pmc/lots/{{lotId}}/disposition" with body:
      """
      {"decision":"REJECT","reason":"Not my decision"}
      """
    Then the HTTP status is 403

  @gmp @negative
  Scenario: Material from a suspended supplier is refused
    When I POST "/api/pmc/lots" with body:
      """
      {"materialId":2,"supplierId":3,"lotNumber":"SUSP-{{ts}}","quantity":10}
      """
    Then the HTTP status is 409
