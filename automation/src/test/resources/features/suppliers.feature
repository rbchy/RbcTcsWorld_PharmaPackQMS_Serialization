Feature: Suppliers
  A supplier is used only as far as QA has qualified it.

  Background:
    Given the QMS API is running
    When I POST "/api/suppliers" with body:
      """
      {"supplierCode":"SUP-{{ts}}","supplierName":"Carton Works","contactEmail":"sales@example.com"}
      """
    Then the HTTP status is 201
    And the response field "qualificationStatus" equals "CONDITIONAL"
    And I capture the response field "id" as "supplierId"
    And I capture the response field "supplierCode" as "supplierCode"

  @gmp @severity=critical @regression
  Scenario: Material of a suspended supplier is not received
    When I PATCH "/api/suppliers/{{supplierId}}/qualification" with body:
      """
      {"status":"SUSPENDED"}
      """
    Then the HTTP status is 200
    When I POST "/api/pmc/lots" with body:
      """
      {"materialId":1,"supplierId":{{supplierId}},"lotNumber":"SUS-{{ts}}","quantity":10,"expiryDate":"2028-12-31"}
      """
    Then the HTTP status is 409
    When I PATCH "/api/suppliers/{{supplierId}}/qualification" with body:
      """
      {"status":"APPROVED"}
      """
    Then the HTTP status is 200
    When I POST "/api/pmc/lots" with body:
      """
      {"materialId":1,"supplierId":{{supplierId}},"lotNumber":"SUS-{{ts}}","quantity":10,"expiryDate":"2028-12-31"}
      """
    Then the HTTP status is 201

  @gmp @severity=critical @negative
  Scenario: Only QA qualifies a supplier
    Given I use the API as "supervisor" with password "super123"
    When I PATCH "/api/suppliers/{{supplierId}}/qualification" with body:
      """
      {"status":"APPROVED"}
      """
    Then the HTTP status is 403
    When I GET "/api/suppliers"
    Then the response field "find { it.supplierCode == '{{supplierCode}}' }.qualificationStatus" equals "CONDITIONAL"

  @severity=normal @negative
  Scenario: A supplier needs a name and a code of its own
    When I POST "/api/suppliers" with body:
      """
      {"supplierCode":"{{supplierCode}}","supplierName":"Copy"}
      """
    Then the HTTP status is 400
    When I POST "/api/suppliers" with body:
      """
      {"supplierCode":"NEW-{{ts}}","supplierName":" "}
      """
    Then the HTTP status is 400
