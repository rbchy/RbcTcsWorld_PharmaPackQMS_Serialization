Feature: Yield limits per product
  The accepted yield belongs to the product; QA sets it with a reason and a signature.

  Background:
    Given the QMS API is running
    When I POST "/api/products" with body:
      """
      {"productCode":"YLD-{{ts}}","productName":"Limits Demo","yieldMin":1,"yieldMax":2}
      """
    Then the HTTP status is 201
    And I capture the response field "id" as "productId"
    And I capture the response field "productCode" as "productCode"

  @gmp @severity=critical @regression
  Scenario: A lot is judged by the limits of its product
    Given I use the API as "qa_user" with password "qa123"
    When I PUT "/api/products/{{productId}}/yield-limits" with body:
      """
      {"min":98.5,"max":100,"reason":"Validation report 12"}
      """
    Then the HTTP status is 200
    And the response field "yieldMin" equals the number "98.5"
    Given I use the API as "admin" with password "admin123"
    When I POST "/api/batches" with body:
      """
      {"batchNumber":"YLB-{{ts}}","productId":{{productId}},"lotSize":1000,"manufacturingDate":"2026-09-01","expiryDate":"2028-09-01"}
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
    When I PUT "/api/products/{{productId}}/oeb" with body:
      """
      {"oeb":1,"reason":"EHS assessment"}
      """
    Then the HTTP status is 200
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
    When I POST "/api/production/runs/{{runId}}/finish" with body:
      """
      {"remarks":"Batch complete"}
      """
    Then the HTTP status is 200
    # 97.98 % would pass the general limits
    When I POST "/api/lot-closings/{{batchId}}/close" with body:
      """
      {"startingQuantity":1000,"unusedQuantity":10}
      """
    Then the HTTP status is 400
    When I POST "/api/lot-closings/{{batchId}}/close" with body:
      """
      {"startingQuantity":1000,"unusedQuantity":10,"explanation":"Slow start of the line"}
      """
    Then the HTTP status is 200
    And the response field "closing.yieldResult" equals "FAIL"
    And the response field "closing.yieldMin" equals the number "98.5"

  @gmp @severity=critical @negative
  Scenario: Limits need QA, a sensible range and a signature
    When I PUT "/api/products/{{productId}}/yield-limits" with body:
      """
      {"min":100,"max":95,"reason":"Typing error"}
      """
    Then the HTTP status is 400
    Given I use the API as "supervisor" with password "super123"
    When I PUT "/api/products/{{productId}}/yield-limits" with body:
      """
      {"min":50,"max":100,"reason":"Easier"}
      """
    Then the HTTP status is 403
    Given I use the API as "qa_user" with password "qa123"
    And I sign without a password
    When I PUT "/api/products/{{productId}}/yield-limits" with body:
      """
      {"min":96,"max":100,"reason":"Validation report 12"}
      """
    Then the HTTP status is 400
    # neither the refused changes nor the product form set anything
    When I GET "/api/products/{{productId}}"
    Then the response field "yieldMin" equals "null"
