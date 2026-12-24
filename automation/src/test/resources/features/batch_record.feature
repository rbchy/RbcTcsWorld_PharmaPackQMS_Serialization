Feature: Digital Batch Record
  One batch shows its whole history, and it is released only when that history is complete.

  Background:
    Given the QMS API is running
    When I POST "/api/batches" with body:
      """
      {"batchNumber":"DBR-{{ts}}","productId":1,"lotSize":100,"manufacturingDate":"2026-09-01","expiryDate":"2028-09-01"}
      """
    Then the HTTP status is 201
    And I capture the response field "id" as "batchId"

  @gmp @severity=critical @negative
  Scenario: An incomplete batch cannot be released by either route
    When I GET "/api/batch-records/{{batchId}}"
    Then the HTTP status is 200
    And the response field "readiness.ready" equals "false"
    When I POST "/api/batch-records/{{batchId}}/release" with body:
      """
      {"reason":"Trying to release early"}
      """
    Then the HTTP status is 409
    When I PATCH "/api/batches/{{batchId}}/status" with body:
      """
      {"status":"RELEASED"}
      """
    Then the HTTP status is 409

  @gmp @severity=critical @regression
  Scenario: A batch with a closed deviation is completed and released
    # packaging material: lot 1 is the released demo carton lot
    When I POST "/api/pmc/lots/1/issue" with body:
      """
      {"batchId":{{batchId}},"quantity":100}
      """
    Then the HTTP status is 201
    When I POST "/api/pmc/lots/1/reconcile" with body:
      """
      {"batchId":{{batchId}},"usedQuantity":98,"rejectedQuantity":2}
      """
    Then the response field "status" equals "RECONCILED"
    # line clearance and production
    Given line 1 is cleared and approved for batch "{{batchId}}"
    When I POST "/api/production/runs" with body:
      """
      {"batchId":{{batchId}},"lineId":1,"equipmentId":1}
      """
    Then the HTTP status is 201
    And I capture the response field "id" as "runId"
    When I POST "/api/in-process-checks" with body:
      """
      {"runId":{{runId}},"sealOk":true,"printOk":true,"expectedCount":10,"actualCount":10}
      """
    Then the response field "result" equals "PASS"
    When I POST "/api/production/entries" with body:
      """
      {"runId":{{runId}},"produced":100,"good":98,"reject":2}
      """
    Then the HTTP status is 201
    When I POST "/api/production/runs/{{runId}}/finish" with body:
      """
      {"remarks":"Batch complete"}
      """
    Then the response field "status" equals "COMPLETED"
    # quality
    When I POST "/api/aql/inspections" with body:
      """
      {"batchId":{{batchId}},"planId":1,"defectsFound":0}
      """
    Then the response field "result" equals "ACCEPT"
    # lot closing reconciles the batch and gives the yield
    When I POST "/api/lot-closings/{{batchId}}/close" with body:
      """
      {"startingQuantity":100,"unusedQuantity":0}
      """
    Then the HTTP status is 200
    And the response field "closing.yieldResult" equals "PASS"
    When I POST "/api/deviations" with body:
      """
      {"deviationNumber":"DEV-DBR-{{ts}}","batchId":{{batchId}},"title":"Print smudge","description":"Two cartons","severity":"MINOR"}
      """
    Then the HTTP status is 201
    And I capture the response field "id" as "deviationId"
    When I POST "/api/capa" with body:
      """
      {"deviationId":{{deviationId}},"actionType":"CORRECTIVE","actionDescription":"Clean the print head"}
      """
    Then the HTTP status is 201
    And I capture the response field "id" as "capaId"
    When I POST "/api/qa-reviews" with body:
      """
      {"batchId":{{batchId}},"reviewType":"FINAL","decision":"PASS"}
      """
    Then the HTTP status is 201
    # the open deviation is now the only blocker
    Given I use the API as "qa_user" with password "qa123"
    When I POST "/api/batch-records/{{batchId}}/release" with body:
      """
      {"reason":"All checks complete"}
      """
    Then the HTTP status is 409
    When I POST "/api/deviations/{{deviationId}}/close" with body:
      """
      {"reason":"Too early"}
      """
    Then the HTTP status is 409
    When I POST "/api/capa/{{capaId}}/close" with body:
      """
      {"effectivenessResult":"No smudge in 500 cartons"}
      """
    Then the response field "status" equals "CLOSED"
    When I POST "/api/deviations/{{deviationId}}/close" with body:
      """
      {"reason":"Corrected and verified"}
      """
    Then the response field "status" equals "CLOSED"
    When I POST "/api/batch-records/{{batchId}}/release" with body:
      """
      {"reason":"All checks complete"}
      """
    Then the HTTP status is 200
    And the response field "batch.batchStatus" equals "RELEASED"
    And the list field "signatures.actionType" contains "RELEASE"
    And the list field "auditTrail.entityName" contains "MaterialTransaction"
    And the list field "materials.lotNumber" contains "ML-001"
    And the list field "lineClearances.status" contains "APPROVED"
    And the list field "signatures.entityName" contains "LineClearance"
    And the list field "signatures.entityName" contains "LotClosing"
    And the response field "reconciliation.status" equals "RECONCILED"
    # a released batch is closed for material
    When I POST "/api/pmc/lots/1/issue" with body:
      """
      {"batchId":{{batchId}},"quantity":1}
      """
    Then the HTTP status is 409

  @gmp @negative
  Scenario: An operator cannot release a batch
    Given I use the API as "operator" with password "operator123"
    When I POST "/api/batch-records/{{batchId}}/release" with body:
      """
      {"reason":"Not allowed"}
      """
    Then the HTTP status is 403

  Scenario: The dashboard reports the platform KPIs
    When I GET "/api/dashboard"
    Then the HTTP status is 200
    And the response field "batchesByStatus.CREATED" is present
    And the response field "lotsInQuarantine" is present
