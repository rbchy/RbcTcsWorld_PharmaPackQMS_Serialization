Feature: Finishing a production run and handing it over between shifts

  Background:
    Given the QMS API is running
    When I POST "/api/batches" with body:
      """
      {"batchNumber":"HND-{{ts}}","productId":1,"lotSize":500,"manufacturingDate":"2026-09-01","expiryDate":"2028-09-01"}
      """
    Then the HTTP status is 201
    And I capture the response field "id" as "batchId"
    Given line 2 is cleared and approved for batch "{{batchId}}"
    When I POST "/api/production/runs" with body:
      """
      {"batchId":{{batchId}},"lineId":2}
      """
    Then the HTTP status is 201
    And I capture the response field "id" as "runId"
    When I POST "/api/production/entries" with body:
      """
      {"runId":{{runId}},"produced":100,"good":97,"reject":3}
      """
    Then the HTTP status is 201

  @gmp @severity=critical @regression
  Scenario: The next shift accepts the run before work goes on
    When I POST "/api/shift-handovers" with body:
      """
      {"runId":{{runId}},"fromShiftId":1,"toShiftId":2,"equipmentCondition":"RUNNING","openIssues":"None"}
      """
    Then the HTTP status is 201
    And the response field "status" equals "PENDING"
    And the response field "quantityGood" equals the number "97"
    And I capture the response field "id" as "handoverId"
    When I POST "/api/production/entries" with body:
      """
      {"runId":{{runId}},"produced":10,"good":10,"reject":0}
      """
    Then the HTTP status is 409
    When I POST "/api/shift-handovers/{{handoverId}}/accept" with body:
      """
      {"remarks":"Accepting my own handover"}
      """
    Then the HTTP status is 409
    Given I use the API as "supervisor" with password "super123"
    When I POST "/api/shift-handovers/{{handoverId}}/accept" with body:
      """
      {"remarks":"Counts agree"}
      """
    Then the HTTP status is 200
    And the response field "status" equals "ACCEPTED"
    When I POST "/api/production/entries" with body:
      """
      {"runId":{{runId}},"produced":10,"good":10,"reject":0}
      """
    Then the HTTP status is 201
    When I GET "/api/batch-records/{{batchId}}"
    Then the list field "handovers.status" contains "ACCEPTED"
    And the list field "signatures.entityName" contains "ShiftHandover"

  @gmp @severity=critical @negative
  Scenario: A line is not cleared or started again while a batch is running on it
    When I perform a line clearance on line 2 for batch "2"
    Then the HTTP status is 409
    When I POST "/api/production/runs" with body:
      """
      {"batchId":{{batchId}},"lineId":2}
      """
    Then the HTTP status is 409
    When I POST "/api/production/runs/{{runId}}/finish" with body:
      """
      {"remarks":"Batch complete"}
      """
    Then the HTTP status is 200
    And the response field "status" equals "COMPLETED"
    When I POST "/api/production/entries" with body:
      """
      {"runId":{{runId}},"produced":1,"good":1,"reject":0}
      """
    Then the HTTP status is 409
    When I perform a line clearance on line 2 for batch "2"
    Then the HTTP status is 201

  @negative
  Scenario: A handover without a word on open issues is refused
    When I POST "/api/shift-handovers" with body:
      """
      {"runId":{{runId}},"fromShiftId":1,"toShiftId":2,"equipmentCondition":"RUNNING"}
      """
    Then the HTTP status is 400
