Feature: Carton and shipper tracking
  Shipper numbers run on through the batch: each shift starts at the last number of the shift before it, plus one.

  Background:
    Given the QMS API is running
    When I POST "/api/batches" with body:
      """
      {"batchNumber":"SHP-{{ts}}","productId":1,"lotSize":14400,"manufacturingDate":"2026-09-01","expiryDate":"2028-09-01"}
      """
    Then the HTTP status is 201
    And I capture the response field "id" as "batchId"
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

  @gmp @severity=critical @regression
  Scenario: The next shift continues the numbering after the handover
    When I POST "/api/shipper-tracking/logs" with body:
      """
      {"runId":{{runId}},"shiftId":2,"workDate":"2026-12-01","checkpointHour":2,"lastNumber":30}
      """
    Then the HTTP status is 409
    When I POST "/api/shift-handovers" with body:
      """
      {"runId":{{runId}},"fromShiftId":1,"toShiftId":2,"equipmentCondition":"RUNNING","openIssues":"None"}
      """
    Then the HTTP status is 201
    And the response field "lastShipperNumber" equals the number "18"
    And I capture the response field "id" as "handoverId"
    Given I use the API as "supervisor" with password "super123"
    When I POST "/api/shift-handovers/{{handoverId}}/accept" with body:
      """
      {}
      """
    Then the HTTP status is 200
    When I POST "/api/shipper-tracking/logs" with body:
      """
      {"runId":{{runId}},"shiftId":2,"workDate":"2026-12-01","checkpointHour":2,"lastNumber":40,"voided":1,"remarks":"One crushed"}
      """
    Then the HTTP status is 201
    And the response field "shifts[1].firstNumber" equals the number "19"
    And the response field "shifts[1].lastNumber" equals the number "40"
    And the response field "goodShippers" equals the number "39"
    When I GET "/api/batch-records/{{batchId}}"
    Then the response field "shippers.nextNumber" equals the number "41"
    And the list field "auditTrail.entityName" contains "ShipperLog"

  @negative
  Scenario: Numbers and checkpoints cannot go backwards
    When I POST "/api/shipper-tracking/logs" with body:
      """
      {"runId":{{runId}},"shiftId":1,"workDate":"2026-12-01","checkpointHour":4,"lastNumber":10}
      """
    Then the HTTP status is 400
    When I POST "/api/shipper-tracking/logs" with body:
      """
      {"runId":{{runId}},"shiftId":1,"workDate":"2026-12-01","checkpointHour":2,"lastNumber":25}
      """
    Then the HTTP status is 409
    When I PUT "/api/shipper-tracking/{{batchId}}/plan" with body:
      """
      {"unitsPerCarton":6,"cartonsPerShipper":36,"standardPerHour":10}
      """
    Then the HTTP status is 409

  @gmp
  Scenario: A typing error in the newest entry is corrected with a reason
    When I GET "/api/shipper-tracking/{{batchId}}"
    Then I capture the response field "logs[0].id" as "logId"
    When I POST "/api/shipper-tracking/logs/{{logId}}/correction" with body:
      """
      {"lastNumber":16,"voided":0,"reason":"Typing error"}
      """
    Then the HTTP status is 200
    And the response field "nextNumber" equals the number "17"
    When I GET "/api/batch-records/{{batchId}}"
    Then the list field "auditTrail.actionType" contains "CORRECT"
