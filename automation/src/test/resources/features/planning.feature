Feature: Packaging orders and crew
  Background:
    Given the QMS API is running
    When I POST "/api/batches" with body:
      """
      {"batchNumber":"PLAN-{{ts}}","productId":1,"lotSize":500,"manufacturingDate":"2026-09-01","expiryDate":"2028-09-01"}
      """
    Then the HTTP status is 201
    And I capture the response field "id" as "batchId"

  Scenario: An order cannot plan more than the batch lot size
    When I POST "/api/packaging-orders" with body:
      """
      {"orderNumber":"PO-{{ts}}","batchId":{{batchId}},"lineId":1,"plannedQuantity":500}
      """
    Then the HTTP status is 201
    And the response field "status" equals "PLANNED"
    When I POST "/api/packaging-orders" with body:
      """
      {"orderNumber":"PO-OVER-{{ts}}","batchId":{{batchId}},"lineId":1,"plannedQuantity":501}
      """
    Then the HTTP status is 400

  @gmp @negative
  Scenario: One employee cannot be placed twice in the same shift
    When I POST "/api/workforce/employees" with body:
      """
      {"employeeCode":"E-{{ts}}","fullName":"Test Packer","jobRole":"PACKER"}
      """
    Then the HTTP status is 201
    And I capture the response field "id" as "employeeId"
    Given employee "{{employeeId}}" has every training since "2026-11-02"
    When I POST "/api/workforce/assignments" with body:
      """
      {"batchId":{{batchId}},"lineId":1,"shiftId":1,"employeeId":{{employeeId}},"workDate":"2026-12-01","duty":"Packing","overtimeMinutes":30}
      """
    Then the HTTP status is 201
    And the response field "shiftCode" equals "S1"
    When I POST "/api/workforce/assignments" with body:
      """
      {"batchId":2,"lineId":2,"shiftId":1,"employeeId":{{employeeId}},"workDate":"2026-12-01","duty":"Packing"}
      """
    Then the HTTP status is 409
