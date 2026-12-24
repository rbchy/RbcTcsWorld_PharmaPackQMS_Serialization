@ui
Feature: Integrated platform screens

  @gmp @severity=critical
  Scenario: A received lot can be issued only after inspection and release
    Given I am logged in as "admin" with password "admin123"
    And I open the "Materials PMC" tab
    When I receive 250 of material "MAT-002 - Blister Foil" from supplier "SUP-001 - Demo Supplier"
    Then the lot cannot be issued
    When the lot passes inspection and is released
    Then the lot can be issued

  # No scenario gives BATCH-DEMO-002 a FINAL QA review, so it always stays blocked
  @gmp @severity=critical @negative
  Scenario: The batch record shows why a batch cannot be released
    Given I am logged in as "qa_user" with password "qa123"
    And I open the "Batch Record" tab
    When I open the batch record of "BATCH-DEMO-002"
    Then the release check "BATCH_STATUS" is "PASS"
    And the release check "QA_REVIEW" is "FAIL"
    And the batch cannot be released

  @gmp @severity=critical
  Scenario: A line clearance needs a second person
    Given line 2 is free
    Given line 2 is cleaned and checked
    And I am logged in as "admin" with password "admin123"
    And I open the "Line Clearance" tab
    When I clear "LINE-02 - Packaging Line 02" for batch "BATCH-DEMO-002"
    And I approve the newest line clearance
    Then I see the notice "A second person must decide"
    When I log out
    Given I am logged in as "qa_user" with password "qa123"
    And I open the "Line Clearance" tab
    When I approve the newest line clearance
    Then I see the notice "Line clearance approved and signed"

  @gmp @severity=critical
  Scenario: The next shift accepts a running batch
    Given line 1 is cleared and approved for batch "1"
    When I POST "/api/production/runs" with body:
      """
      {"batchId":1,"lineId":1}
      """
    Then the HTTP status is 201
    Given I am logged in as "supervisor" with password "super123"
    And I open the "Shift Handover" tab
    When I hand the run of batch "BATCH-DEMO-001" on "LINE-01" over from "First Shift" to "Second Shift"
    Then I see the notice "waiting for the next shift"
    When I accept the newest handover
    Then I see the notice "The next shift must accept"
    When I log out
    Given I am logged in as "operator" with password "operator123"
    And I open the "Shift Handover" tab
    When I accept the newest handover
    Then I see the notice "Handover accepted and signed"
    Given line 1 is free

  @gmp @severity=critical
  Scenario: The system gives the first shipper number
    When I POST "/api/batches" with body:
      """
      {"batchNumber":"UISHP-{{ts}}","productId":1,"lotSize":14400,"manufacturingDate":"2026-09-01","expiryDate":"2028-09-01"}
      """
    Then the HTTP status is 201
    And I capture the response field "id" as "batchId"
    And I capture the response field "batchNumber" as "batchNumber"
    When I PUT "/api/shipper-tracking/{{batchId}}/plan" with body:
      """
      {"unitsPerCarton":4,"cartonsPerShipper":36,"firstShipperNumber":1,"standardPerHour":10}
      """
    Then the HTTP status is 200
    Given line 1 is cleared and approved for batch "{{batchId}}"
    When I POST "/api/production/runs" with body:
      """
      {"batchId":{{batchId}},"lineId":1}
      """
    Then the HTTP status is 201
    Given I am logged in as "operator" with password "operator123"
    And I open the "Shipper Tracking" tab
    When I choose the captured batch "{{batchNumber}}" for shipper tracking
    Then the next shipper number is "1"
    When I log shippers for "First Shift" at "Hour 2" up to number 21
    Then the next shipper number is "22"
    Given line 1 is free

  @gmp @severity=critical
  Scenario: The yield is shown before the lot is closed
    When I POST "/api/batches" with body:
      """
      {"batchNumber":"UILOT-{{ts}}","productId":1,"lotSize":1000,"manufacturingDate":"2026-09-01","expiryDate":"2028-09-01"}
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
    Given line 1 is cleared and approved for batch "{{batchId}}"
    When I POST "/api/production/runs" with body:
      """
      {"batchId":{{batchId}},"lineId":1}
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
    Given I am logged in as "supervisor" with password "super123"
    And I open the "Lot Closing" tab
    When I choose the captured batch "{{batchNumber}}" for lot closing
    And I enter 1000 starting and 10 unused units
    Then the live yield shows "97.98"
    When I close the lot
    And I sign on screen with the password "not-my-password"
    Then the signature is refused on screen
    When I sign on screen with the password "super123"
    Then I see the notice "Lot closed and signed"

  @severity=normal
  Scenario: A report is read on screen and downloaded
    Given I am logged in as "supervisor" with password "super123"
    And I open the "Reports" tab
    When I choose the report "Batches"
    Then the report shows the column "Open deviations"
    When I download the report
    Then I see the notice "Excel file downloaded"

  @gmp @severity=critical
  Scenario: A new user chooses an own password at the first login
    When I POST "/api/users" with body:
      """
      {"username":"user-{{ts}}","fullName":"New Colleague","email":"new@example.com","roles":["SUPERVISOR"],"password":"Temporary1"}
      """
    Then the HTTP status is 201
    And I capture the response field "id" as "newId"
    And I capture the response field "username" as "newUser"
    When I log in as the captured user "{{newUser}}" with password "Temporary1"
    And I replace the password "Temporary1" by "MyOwnSecret2"
    Then the main navigation is shown

  @gmp @severity=critical
  Scenario: Shipper labels are previewed and checked by their code
    When I POST "/api/batches" with body:
      """
      {"batchNumber":"UILBL-{{ts}}","productId":1,"lotSize":14400,"manufacturingDate":"2026-09-01","expiryDate":"2028-09-01"}
      """
    Then the HTTP status is 201
    And I capture the response field "id" as "batchId"
    And I capture the response field "batchNumber" as "batchNumber"
    When I PUT "/api/shipper-tracking/{{batchId}}/plan" with body:
      """
      {"unitsPerCarton":4,"cartonsPerShipper":36,"firstShipperNumber":1,"standardPerHour":10}
      """
    Then the HTTP status is 200
    Given I am logged in as "supervisor" with password "super123"
    And I open the "Labels" tab
    When I choose the captured batch "{{batchNumber}}" for labels
    And I make shipper labels up to number 3
    Then the preview shows a barcode for number "000001"
    When I check the label in the preview
    Then the check says "Shipper 1"

  @gmp @severity=critical
  Scenario: QA sets the yield limits of a product on screen
    When I POST "/api/products" with body:
      """
      {"productCode":"UIYLD-{{ts}}","productName":"Limits Demo","yieldMin":1,"yieldMax":2}
      """
    Then the HTTP status is 201
    And I capture the response field "id" as "productId"
    And I capture the response field "productCode" as "productCode"
    Given I am logged in as "qa_user" with password "qa123"
    And I open the "Products" tab
    When I set the yield limits of the captured product "{{productCode}}" to "97.5" and "101"
    Then I see the notice "Yield limits saved and signed"
    And the product list shows "97.5-101" for the captured product "{{productCode}}"

  @gmp @severity=critical
  Scenario: A demo batch is made on the dashboard and released on screen
    Given I am logged in as "admin" with password "admin123"
    When I make a demo batch to release myself
    Then the release check "QA_REVIEW" is "PASS"
    When I release the open batch record
    Then I see the notice "Batch released and signed"
