Feature: Training records
  Nobody is placed on a line without every training that its product needs.

  Background:
    Given the QMS API is running
    When I POST "/api/workforce/employees" with body:
      """
      {"employeeCode":"T-{{ts}}","fullName":"New Packer","jobRole":"PACKER"}
      """
    Then the HTTP status is 201
    And I capture the response field "id" as "employeeId"

  @gmp @severity=blocker @regression
  Scenario: An untrained employee is refused, a trained one is placed
    When I POST "/api/workforce/assignments" with body:
      """
      {"batchId":2,"lineId":2,"shiftId":1,"employeeId":{{employeeId}},"workDate":"2026-12-03","duty":"Packing"}
      """
    Then the HTTP status is 409
    Given employee "{{employeeId}}" has every training since "2026-11-02"
    When I GET "/api/training/matrix"
    Then the response field "employees.find { it.employeeId == {{employeeId}} }.upToOeb" equals "5"
    When I POST "/api/workforce/assignments" with body:
      """
      {"batchId":2,"lineId":2,"shiftId":1,"employeeId":{{employeeId}},"workDate":"2026-12-03","duty":"Packing"}
      """
    Then the HTTP status is 201
    # the year of the training is over
    When I POST "/api/workforce/assignments" with body:
      """
      {"batchId":2,"lineId":2,"shiftId":1,"employeeId":{{employeeId}},"workDate":"2027-11-03","duty":"Packing"}
      """
    Then the HTTP status is 409

  @gmp @severity=critical @negative
  Scenario: A training needs the signature of the trainer
    Given I sign with the password "not-my-password"
    When I POST "/api/training/sessions" with body:
      """
      {"courseId":1,"trainedOn":"2026-11-02","passed":true,"employeeIds":[{{employeeId}}]}
      """
    Then the HTTP status is 403
    When I GET "/api/training/matrix"
    Then the response field "employees.find { it.employeeId == {{employeeId}} }.upToOeb" equals "0"
