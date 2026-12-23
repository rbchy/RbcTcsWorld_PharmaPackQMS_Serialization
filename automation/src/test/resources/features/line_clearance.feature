Feature: Line clearance
  Production starts only on a line that was cleared for the batch and approved by a second person from QA.

  Background:
    Given the QMS API is running
    When I POST "/api/batches" with body:
      """
      {"batchNumber":"LCL-{{ts}}","productId":1,"lotSize":500,"manufacturingDate":"2026-09-01","expiryDate":"2028-09-01"}
      """
    Then the HTTP status is 201
    And I capture the response field "id" as "batchId"
    And line 2 is free

  @gmp @severity=critical @regression
  Scenario: Production is refused until QA approves the line clearance
    When I POST "/api/production/runs" with body:
      """
      {"batchId":{{batchId}},"lineId":2}
      """
    Then the HTTP status is 409
    When I perform a line clearance on line 2 for batch "{{batchId}}"
    Then the HTTP status is 201
    And the response field "status" equals "PENDING"
    And I capture the response field "id" as "clearanceId"
    When I POST "/api/production/runs" with body:
      """
      {"batchId":{{batchId}},"lineId":2}
      """
    Then the HTTP status is 409
    Given I use the API as "qa_user" with password "qa123"
    When I POST "/api/line-clearances/{{clearanceId}}/decision" with body:
      """
      {"decision":"APPROVE","reason":"Checked at the line"}
      """
    Then the HTTP status is 200
    And the response field "status" equals "APPROVED"
    When I POST "/api/production/runs" with body:
      """
      {"batchId":{{batchId}},"lineId":2}
      """
    Then the HTTP status is 201

  @gmp @severity=critical @negative
  Scenario: Clearing the line for another batch ends the earlier approval
    Given line 2 is cleared and approved for batch "{{batchId}}"
    And line 2 is cleared and approved for batch "2"
    When I POST "/api/production/runs" with body:
      """
      {"batchId":{{batchId}},"lineId":2}
      """
    Then the HTTP status is 409

  @gmp @severity=critical @negative
  Scenario: The person who cleared the line cannot approve it, and neither can an operator
    When I perform a line clearance on line 2 for batch "{{batchId}}"
    And I capture the response field "id" as "clearanceId"
    When I POST "/api/line-clearances/{{clearanceId}}/decision" with body:
      """
      {"decision":"APPROVE","reason":"Approving my own work"}
      """
    Then the HTTP status is 409
    Given I use the API as "operator" with password "operator123"
    When I POST "/api/line-clearances/{{clearanceId}}/decision" with body:
      """
      {"decision":"APPROVE","reason":"Not my role"}
      """
    Then the HTTP status is 403

  @gmp @negative
  Scenario: An incomplete checklist is refused
    When I POST "/api/line-clearances" with body:
      """
      {"batchId":{{batchId}},"lineId":2,"checks":[{"code":"LINE_CLEANED","result":"PASS"}]}
      """
    Then the HTTP status is 400
