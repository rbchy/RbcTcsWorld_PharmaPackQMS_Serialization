Feature: Cleaning log and OEB classes
  A line is cleared only when it is clean and built for the class of the product.

  Background:
    Given the QMS API is running
    And line 2 is free
    When I POST "/api/products" with body:
      """
      {"productCode":"OEB-{{ts}}","productName":"Classified Tablets"}
      """
    Then the HTTP status is 201
    And I capture the response field "id" as "productId"
    When I POST "/api/batches" with body:
      """
      {"batchNumber":"OEB-{{ts}}","productId":{{productId}},"lotSize":500,"manufacturingDate":"2026-09-01","expiryDate":"2028-09-01"}
      """
    Then the HTTP status is 201
    And I capture the response field "id" as "batchId"

  @gmp @severity=blocker @regression
  Scenario: A product without a class, or above the class of the line, does not go on the line
    When I perform a line clearance on line 2 for batch "{{batchId}}"
    Then the HTTP status is 409
    Given I use the API as "supervisor" with password "super123"
    When I send PUT "/api/products/{{productId}}/oeb" without data
    Then the HTTP status is 403
    Given I use the API as "qa_user" with password "qa123"
    When I PUT "/api/products/{{productId}}/oeb" with body:
      """
      {"oeb":4,"reason":"EHS assessment"}
      """
    Then the HTTP status is 200
    And the response field "oeb" equals the number "4"
    When I perform a line clearance on line 2 for batch "{{batchId}}"
    Then the HTTP status is 409
    When I PUT "/api/products/{{productId}}/oeb" with body:
      """
      {"oeb":2,"reason":"Assessment corrected"}
      """
    Then the HTTP status is 200
    When I perform a line clearance on line 2 for batch "{{batchId}}"
    Then the HTTP status is 201
    And the response field "cleaningId" is present

  @gmp @severity=critical @negative
  Scenario: A cleaning is checked by a second person, and ends with the next run
    When I POST "/api/cleanings" with body:
      """
      {"lineId":2,"type":"MAJOR","method":"Vacuumed and wiped"}
      """
    Then the HTTP status is 201
    And the response field "status" equals "CLEANED"
    And I capture the response field "id" as "cleaningId"
    When I POST "/api/cleanings/{{cleaningId}}/verification" with body:
      """
      {"decision":"VERIFY","reason":"My own work"}
      """
    Then the HTTP status is 409
    Given line 2 is cleared and approved for batch "2"
    When I POST "/api/production/runs" with body:
      """
      {"batchId":2,"lineId":2}
      """
    Then the HTTP status is 201
    When I POST "/api/cleanings" with body:
      """
      {"lineId":2,"type":"MINOR","method":"While it runs"}
      """
    Then the HTTP status is 409
