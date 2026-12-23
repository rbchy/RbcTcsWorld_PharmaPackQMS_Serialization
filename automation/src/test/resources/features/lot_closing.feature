Feature: Lot closing and batch yield
  Closing ends packaging: it reconciles the batch, works out the yield, and stops further work until QA reopens the lot.

  Background:
    Given the QMS API is running
    When I POST "/api/batches" with body:
      """
      {"batchNumber":"LOT-{{ts}}","productId":1,"lotSize":1000,"manufacturingDate":"2026-09-01","expiryDate":"2028-09-01"}
      """
    Then the HTTP status is 201
    And I capture the response field "id" as "batchId"
    And I capture the response field "batchNumber" as "batchNumber"
    When I POST "/api/pmc/lots/1/issue" with body:
      """
      {"batchId":{{batchId}},"quantity":100}
      """
    Then the HTTP status is 201
    When I POST "/api/pmc/lots/1/reconcile" with body:
      """
      {"batchId":{{batchId}},"usedQuantity":100,"rejectedQuantity":0}
      """
    Then the response field "status" equals "RECONCILED"
    Given line 2 is cleared and approved for batch "{{batchId}}"
    When I POST "/api/production/runs" with body:
      """
      {"batchId":{{batchId}},"lineId":2}
      """
    Then the HTTP status is 201
    And I capture the response field "id" as "runId"
    When I POST "/api/production/entries" with body:
      """
      {"runId":{{runId}},"produced":990,"good":970,"reject":20}
      """
    Then the HTTP status is 201

  @gmp @severity=critical @regression
  Scenario: A lot is closed, protected, and reopened only by QA
    When I POST "/api/lot-closings/{{batchId}}/close" with body:
      """
      {"startingQuantity":1000,"unusedQuantity":10}
      """
    Then the HTTP status is 409
    When I POST "/api/production/runs/{{runId}}/finish" with body:
      """
      {"remarks":"Batch complete"}
      """
    Then the HTTP status is 200
    When I POST "/api/lot-closings/{{batchId}}/close" with body:
      """
      {"startingQuantity":1000,"unusedQuantity":10}
      """
    Then the HTTP status is 200
    And the response field "closing.yieldPercent" equals the number "97.98"
    And the response field "closing.yieldResult" equals "PASS"
    And the response field "closing.variance" equals the number "0"
    When I GET "/api/batches/{{batchId}}"
    Then the response field "batchStatus" equals "PACKAGING_COMPLETED"
    # no way around the closed lot
    When I POST "/api/pmc/lots/1/issue" with body:
      """
      {"batchId":{{batchId}},"quantity":1}
      """
    Then the HTTP status is 409
    When I perform a line clearance on line 2 for batch "{{batchId}}"
    Then the HTTP status is 409
    When I PATCH "/api/batches/{{batchId}}/status" with body:
      """
      {"status":"PACKAGING_IN_PROGRESS"}
      """
    Then the HTTP status is 409
    When I POST "/api/reconciliations" with body:
      """
      {"batchId":{{batchId}},"startingQuantity":1,"goodQuantity":1}
      """
    Then the HTTP status is 409
    Given I use the API as "supervisor" with password "super123"
    When I POST "/api/lot-closings/{{batchId}}/reopen" with body:
      """
      {"reason":"Not my decision"}
      """
    Then the HTTP status is 403
    Given I use the API as "qa_user" with password "qa123"
    When I POST "/api/lot-closings/{{batchId}}/reopen" with body:
      """
      {"reason":"Unused units counted wrongly"}
      """
    Then the HTTP status is 200
    And the response field "closing.status" equals "REOPENED"
    When I GET "/api/batch-records/{{batchId}}"
    Then the response field "reconciliation.status" equals "RECALCULATION_REQUIRED"

  @gmp @severity=critical @negative
  Scenario: Missing units need an explanation, and an operator cannot close
    When I POST "/api/production/runs/{{runId}}/finish" with body:
      """
      {"remarks":"Batch complete"}
      """
    Then the HTTP status is 200
    When I POST "/api/lot-closings/{{batchId}}/close" with body:
      """
      {"startingQuantity":1000,"unusedQuantity":5}
      """
    Then the HTTP status is 400
    When I POST "/api/lot-closings/{{batchId}}/close" with body:
      """
      {"startingQuantity":1000,"unusedQuantity":5,"explanation":"Five units lost at start-up"}
      """
    Then the HTTP status is 200
    And the response field "closing.variance" equals the number "5"
    When I GET "/api/batch-records/{{batchId}}"
    Then the response field "reconciliation.status" equals "INVESTIGATION_REQUIRED"
    Given I use the API as "operator" with password "operator123"
    When I POST "/api/lot-closings/{{batchId}}/close" with body:
      """
      {"startingQuantity":1000,"unusedQuantity":10}
      """
    Then the HTTP status is 403
