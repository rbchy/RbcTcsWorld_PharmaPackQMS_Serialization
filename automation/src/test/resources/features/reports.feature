Feature: Reports Centre
  The same figures on screen and in the Excel file, for a chosen period.

  Background:
    Given the QMS API is running

  @gmp @severity=critical @regression
  Scenario: A closed batch appears in the batch, yield and material reports
    When I POST "/api/batches" with body:
      """
      {"batchNumber":"RPT-{{ts}}","productId":1,"lotSize":1000,"manufacturingDate":"2026-09-01","expiryDate":"2028-09-01"}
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
    When I POST "/api/lot-closings/{{batchId}}/close" with body:
      """
      {"startingQuantity":1000,"unusedQuantity":10}
      """
    Then the HTTP status is 200
    When I GET "/api/reports/yield"
    Then the report has a row "{{batchNumber}}" with "97.98" in column "Yield %"
    When I GET "/api/reports/materials"
    Then the report has a row "{{batchNumber}}" with "RECONCILED" in column "Reconciliation"
    When I GET "/api/reports/batches?from=2026-09-01&to=2026-09-01"
    Then the report has a row "{{batchNumber}}" with "PACKAGING_COMPLETED" in column "Status"
    When I GET "/api/reports/batches?from=2026-09-02"
    Then the report has no row "{{batchNumber}}"
    When I GET "/api/reports/all/excel"
    Then the response is an Excel file that contains "{{batchNumber}}"
    When I GET "/api/audit-trails"
    Then the list field "actionType" contains "EXPORT"

  @severity=normal @regression
  Scenario: The shipper report has one row per shift
    When I POST "/api/batches" with body:
      """
      {"batchNumber":"RSH-{{ts}}","productId":1,"lotSize":14400,"manufacturingDate":"2026-09-01","expiryDate":"2028-09-01"}
      """
    Then the HTTP status is 201
    And I capture the response field "id" as "batchId"
    And I capture the response field "batchNumber" as "batchNumber"
    When I PUT "/api/shipper-tracking/{{batchId}}/plan" with body:
      """
      {"unitsPerCarton":4,"cartonsPerShipper":36,"firstShipperNumber":1,"standardPerHour":10}
      """
    Then the HTTP status is 200
    And the response field "plannedShippers" equals the number "100"
    Given line 2 is cleared and approved for batch "{{batchId}}"
    When I POST "/api/production/runs" with body:
      """
      {"batchId":{{batchId}},"lineId":2}
      """
    Then the HTTP status is 201
    And I capture the response field "id" as "runId"
    When I POST "/api/shipper-tracking/logs" with body:
      """
      {"runId":{{runId}},"shiftId":1,"workDate":"2026-12-01","checkpointHour":2,"lastNumber":18}
      """
    Then the HTTP status is 201
    And the response field "nextNumber" equals the number "19"
    And the response field "logs[0].efficiencyPercent" equals the number "90"
    When I GET "/api/reports/shippers?from=2026-12-01&to=2026-12-01"
    Then the report has a row "{{batchNumber}}" with "18" in column "Good shippers"
    When I GET "/api/reports/shippers/excel?from=2026-12-01"
    Then the response is an Excel file that contains "{{batchNumber}}"

  @severity=normal @negative
  Scenario Outline: A wrong request is refused with <status>
    When I GET "<path>"
    Then the HTTP status is <status>

    Examples:
      | path                                              | status |
      | /api/reports/unknown                              | 400    |
      | /api/reports/yield?from=2026-12-02&to=2026-12-01  | 400    |
      | /api/reports/yield/excel?from=yesterday           | 400    |

  @severity=critical @negative
  Scenario: A report needs a login
    When I GET "/api/reports/all/excel" without authentication
    Then the HTTP status is 401
