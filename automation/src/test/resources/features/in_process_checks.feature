Feature: Hourly in-process checks
  Seal, print and count are checked every hour; a failed check stops the entries.

  Background:
    Given the QMS API is running
    When I POST "/api/batches" with body:
      """
      {"batchNumber":"IPC-{{ts}}","productId":1,"lotSize":500,"manufacturingDate":"2026-09-01","expiryDate":"2028-09-01"}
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
    Given I use the API as "operator" with password "operator123"

  @gmp @severity=blocker @regression
  Scenario: Entries wait until a failed check is followed by a good one
    When I POST "/api/in-process-checks" with body:
      """
      {"runId":{{runId}},"sealOk":true,"printOk":true,"expectedCount":10,"actualCount":9}
      """
    Then the HTTP status is 400
    When I POST "/api/in-process-checks" with body:
      """
      {"runId":{{runId}},"sealOk":true,"printOk":true,"expectedCount":10,"actualCount":9,"remarks":"One carton short"}
      """
    Then the HTTP status is 201
    And the response field "result" equals "FAIL"
    When I POST "/api/production/entries" with body:
      """
      {"runId":{{runId}},"produced":100,"good":100,"reject":0}
      """
    Then the HTTP status is 409
    When I POST "/api/in-process-checks" with body:
      """
      {"runId":{{runId}},"sealOk":true,"printOk":true,"expectedCount":10,"actualCount":10}
      """
    Then the response field "result" equals "PASS"
    When I POST "/api/production/entries" with body:
      """
      {"runId":{{runId}},"produced":100,"good":100,"reject":0}
      """
    Then the HTTP status is 201
    # the failed check needs a deviation before the release
    When I GET "/api/batch-records/{{batchId}}"
    Then the response field "readiness.checks.find { it.code == 'IN_PROCESS' }.status" equals "FAIL"
    And the response field "inProcessChecks.size()" equals the number "2"

  @severity=normal
  Scenario: The list of running lines shows when the next check is due
    When I GET "/api/in-process-checks/due"
    Then the HTTP status is 200
    And the response field "find { it.runId == {{runId}} }.overdue" equals "false"
