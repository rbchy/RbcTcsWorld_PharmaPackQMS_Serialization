@api @gmp @negative
Feature: What each role may change
  A user interface can hide a button; the server has to refuse the request. The unit test AccessPolicyTest proves that every
  address has a rule, these scenarios prove that the running system applies the rules.

  Background:
    Given the QMS API is running

  @severity=critical
  Scenario Outline: <user> may not <method> <address>
    Given I use the API as "<user>" with password "<password>"
    When I send <method> "<address>" without data
    Then the HTTP status is 403

    Examples:
      | user       | password    | method | address                       |
      | operator   | operator123 | POST   | /api/products                 |
      | operator   | operator123 | PUT    | /api/products/1               |
      | operator   | operator123 | DELETE | /api/products/1               |
      | operator   | operator123 | POST   | /api/master/lines             |
      | operator   | operator123 | POST   | /api/batches                  |
      | operator   | operator123 | PATCH  | /api/batches/1/status         |
      | operator   | operator123 | POST   | /api/qa-reviews               |
      | operator   | operator123 | POST   | /api/aql/inspections          |
      | operator   | operator123 | POST   | /api/capa                     |
      | operator   | operator123 | POST   | /api/reconciliations          |
      | operator   | operator123 | PUT    | /api/line/devices/PRINTER-01  |
      | operator   | operator123 | PUT    | /api/shipper-tracking/1/plan  |
      | inspector  | inspect123  | POST   | /api/production/runs          |
      | inspector  | inspect123  | POST   | /api/production/entries       |
      | inspector  | inspect123  | POST   | /api/line-clearances          |
      | inspector  | inspect123  | POST   | /api/pmc/lots/1/issue         |
      | inspector  | inspect123  | POST   | /api/serialization/commission |
      | inspector  | inspect123  | POST   | /api/lot-closings/1/close     |
      | supervisor | super123    | POST   | /api/products                 |
      | supervisor | super123    | POST   | /api/qa-reviews               |
      | supervisor | super123    | POST   | /api/aql/inspections          |
      | supervisor | super123    | POST   | /api/deviations/1/close       |
      | supervisor | super123    | POST   | /api/batch-records/1/release  |
      | supervisor | super123    | POST   | /api/users                    |
      | qa_user    | qa123       | POST   | /api/users                    |
      | qa_user    | qa123       | POST   | /api/no-such-address          |
      | operator   | operator123 | PUT    | /api/products/1/oeb           |
      | operator   | operator123 | POST   | /api/training/sessions        |
      | operator   | operator123 | POST   | /api/cleanings/1/verification |
      | inspector  | inspect123  | POST   | /api/cleanings                |
      | supervisor | super123    | PUT    | /api/master/lines/1/max-oeb   |
      | supervisor | super123    | POST   | /api/training/courses         |

  @severity=critical
  Scenario Outline: <user> may <method> <address>, and is told what is missing
    Given I use the API as "<user>" with password "<password>"
    When I send <method> "<address>" without data
    Then the HTTP status is 400

    Examples:
      | user       | password    | method | address              |
      | operator   | operator123 | POST   | /api/deviations      |
      | supervisor | super123    | POST   | /api/reconciliations |
      | inspector  | inspect123  | POST   | /api/aql/inspections |
      | qa_user    | qa123       | POST   | /api/qa-reviews      |
      | supervisor | super123    | POST   | /api/capa            |

  @severity=blocker
  Scenario: An inspector cannot give the final review, and no review carries another name
    Given I use the API as "inspector" with password "inspect123"
    When I POST "/api/qa-reviews" with body:
      """
      {"batchId":1,"reviewType":"FINAL","decision":"PASS"}
      """
    Then the HTTP status is 403
    When I POST "/api/qa-reviews" with body:
      """
      {"batchId":1,"reviewerId":1,"reviewType":"IPQC","decision":"PASS"}
      """
    Then the HTTP status is 201
    And the response field "reviewerId" equals "5"

  @severity=blocker
  Scenario: A supervisor stops a batch, QA decides how it goes on
    When I POST "/api/batches" with body:
      """
      {"batchNumber":"ROLE-{{ts}}","productId":1,"lotSize":500,"manufacturingDate":"2026-09-01","expiryDate":"2028-09-01"}
      """
    Then the HTTP status is 201
    And I capture the response field "id" as "batchId"
    Given I use the API as "supervisor" with password "super123"
    When I PATCH "/api/batches/{{batchId}}/status" with body:
      """
      {"status":"HOLD"}
      """
    Then the HTTP status is 200
    When I PATCH "/api/batches/{{batchId}}/status" with body:
      """
      {"status":"READY_FOR_PACKAGING"}
      """
    Then the HTTP status is 403
    Given I use the API as "qa_user" with password "qa123"
    When I PATCH "/api/batches/{{batchId}}/status" with body:
      """
      {"status":"REJECTED"}
      """
    Then the HTTP status is 200
    When I PATCH "/api/batches/{{batchId}}/status" with body:
      """
      {"status":"READY_FOR_PACKAGING"}
      """
    Then the HTTP status is 409

  @severity=blocker
  Scenario: A new product never overwrites an existing one
    When I POST "/api/products" with body:
      """
      {"id":1,"productCode":"OVER-{{ts}}","productName":"Not Product One"}
      """
    Then the HTTP status is 201
    When I GET "/api/products/1"
    Then the response field "productCode" equals "PMP-001"

  @severity=critical
  Scenario: A product that has batches cannot be deleted
    When I send DELETE "/api/products/1" without data
    Then the HTTP status is 409
    When I GET "/api/products/1"
    Then the HTTP status is 200

  @severity=critical
  Scenario: A negative quantity cannot balance a reconciliation
    When I POST "/api/reconciliations" with body:
      """
      {"batchId":1,"startingQuantity":100,"goodQuantity":110,"rejectQuantity":-10,"unusedQuantity":0}
      """
    Then the HTTP status is 400
