Feature: Shipper and pallet labels
  Every label is recorded, so the labels in circulation can be accounted for.

  Background:
    Given the QMS API is running
    When I POST "/api/batches" with body:
      """
      {"batchNumber":"LBL-{{ts}}","productId":1,"lotSize":14400,"manufacturingDate":"2026-09-01","expiryDate":"2028-09-01"}
      """
    Then the HTTP status is 201
    And I capture the response field "id" as "batchId"
    And I capture the response field "batchNumber" as "batchNumber"
    When I PUT "/api/shipper-tracking/{{batchId}}/plan" with body:
      """
      {"unitsPerCarton":4,"cartonsPerShipper":36,"firstShipperNumber":1,"standardPerHour":10}
      """
    Then the HTTP status is 200

  @gmp @severity=critical @regression
  Scenario: Labels are recorded, reprinted with a reason, and recognised by their code
    When I POST "/api/labels/{{batchId}}/shippers" with body:
      """
      {"first":1,"last":20}
      """
    Then the HTTP status is 201
    And the response field "labels.size()" equals "20"
    And the response field "labels[0].units" equals the number "144"
    And the response field "labels[0].batchNumber" equals "{{batchNumber}}"
    And the response field "state.nextShipperLabel" equals the number "21"
    And I capture the response field "labels[4].code" as "code"
    When I POST "/api/labels/{{batchId}}/shippers" with body:
      """
      {"first":5,"last":5}
      """
    Then the HTTP status is 400
    When I POST "/api/labels/{{batchId}}/shippers" with body:
      """
      {"first":5,"last":5,"units":100,"reason":"Label torn"}
      """
    Then the HTTP status is 201
    And the response field "state.prints[1].reprint" equals "true"
    When I GET "/api/labels/scan/{{code}}"
    Then the response field "batchNumber" equals "{{batchNumber}}"
    And the response field "number" equals the number "5"
    And the response field "timesPrinted" equals the number "2"
    And the response field "packed" equals "false"
    When I GET "/api/labels/scan/S{{batchId}}-000099"
    Then the HTTP status is 404
    # the quantity on the labels must stay true
    When I PUT "/api/shipper-tracking/{{batchId}}/plan" with body:
      """
      {"unitsPerCarton":4,"cartonsPerShipper":24,"firstShipperNumber":1,"standardPerHour":10}
      """
    Then the HTTP status is 409

  @gmp @severity=critical @regression
  Scenario: Pallets hold packed shippers only and follow each other
    When I POST "/api/labels/{{batchId}}/pallets" with body:
      """
      {"lastShipper":10}
      """
    Then the HTTP status is 409
    Given line 2 is cleared and approved for batch "{{batchId}}"
    When I POST "/api/production/runs" with body:
      """
      {"batchId":{{batchId}},"lineId":2}
      """
    Then the HTTP status is 201
    And I capture the response field "id" as "runId"
    When I POST "/api/shipper-tracking/logs" with body:
      """
      {"runId":{{runId}},"shiftId":1,"workDate":"2026-12-01","checkpointHour":2,"lastNumber":18,"voided":1,"remarks":"Shipper 7 damaged"}
      """
    Then the HTTP status is 201
    And I capture the response field "logs[0].id" as "logId"
    When I POST "/api/labels/{{batchId}}/pallets" with body:
      """
      {"lastShipper":10,"voided":1}
      """
    Then the HTTP status is 201
    And the response field "pallets[0].shippers" equals the number "9"
    And the response field "pallets[0].units" equals the number "1296"
    And the response field "nextPalletFirst" equals the number "11"
    And I capture the response field "pallets[0].id" as "palletId"
    When I POST "/api/labels/{{batchId}}/pallets" with body:
      """
      {"lastShipper":19}
      """
    Then the HTTP status is 409
    When I POST "/api/labels/pallets/{{palletId}}/print" with body:
      """
      {"copies":2}
      """
    Then the HTTP status is 201
    And the response field "labels[0].firstShipper" equals the number "1"
    And the response field "labels[0].lastShipper" equals the number "10"
    When I POST "/api/labels/pallets/{{palletId}}/print" with body:
      """
      {}
      """
    Then the HTTP status is 400
    # the shipper log cannot drop below what is on a pallet
    When I POST "/api/shipper-tracking/logs/{{logId}}/correction" with body:
      """
      {"lastNumber":9,"voided":1,"reason":"Counted again"}
      """
    Then the HTTP status is 409
    When I GET "/api/batch-records/{{batchId}}"
    Then the response field "labels.pallets[0].palletNumber" equals the number "1"
    And the list field "auditTrail.entityName" contains "Pallet"
