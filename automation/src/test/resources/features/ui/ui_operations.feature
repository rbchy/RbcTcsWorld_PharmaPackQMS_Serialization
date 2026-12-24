@ui
Feature: Planning and quality records on screen
  The forms are filled as a user does it: by their labels. The rules behind them have their own API scenarios.

  Background:
    Given the QMS API is running

  @severity=critical
  Scenario: A supervisor plans an order and places a colleague
    When I POST "/api/batches" with body:
      """
      {"batchNumber":"UIPLN-{{ts}}","productId":1,"lotSize":500,"manufacturingDate":"2026-09-01","expiryDate":"2028-09-01"}
      """
    Then the HTTP status is 201
    And I capture the response field "id" as "batchId"
    And I capture the response field "batchNumber" as "batchNumber"
    Given I am logged in as "supervisor" with password "super123"
    And I open the "Planning" tab
    When I fill the form "Create order" and save it:
      | Order Number     | PO-{{batchNumber}} |
      | Batch            | {{batchNumber}}    |
      | Line             | LINE-01            |
      | Planned Quantity | 501                |
    Then I see the notice "cannot exceed the batch lot size"
    When I fill the form "Create order" and save it:
      | Planned Quantity | 500 |
    Then I see the notice "Packaging order created"
    And a row on screen shows:
      | PO-{{batchNumber}} |
      | {{batchNumber}}    |
      | 500                |
    When I fill the form "Add employee" and save it:
      | Employee Code | E-{{batchNumber}} |
      | Full Name     | Planned Colleague |
    Then I see the notice "Employee added"
    When I fill the form "Place employee" and save it:
      | Batch     | {{batchNumber}}   |
      | Line      | LINE-01           |
      | Shift     | First Shift       |
      | Employee  | E-{{batchNumber}} |
      | Work Date | 2026-12-01        |
      | Duty      | Cartoner          |
    Then I see the notice "is not trained"
    And I open the "Training" tab
    When every employee is trained in every course since "2026-11-02" on screen
    And I open the "Planning" tab
    When I fill the form "Place employee" and save it:
      | Batch     | {{batchNumber}}   |
      | Line      | LINE-01           |
      | Shift     | First Shift       |
      | Employee  | E-{{batchNumber}} |
      | Work Date | 2026-12-01        |
      | Duty      | Cartoner          |
    Then I see the notice "Employee placed"
    And a row on screen shows:
      | 2026-12-01                          |
      | First Shift                         |
      | E-{{batchNumber}} Planned Colleague |
      | Cartoner                            |

  @gmp @severity=critical
  Scenario: The AQL plan decides whether an inspection is accepted
    When I POST "/api/batches" with body:
      """
      {"batchNumber":"UIAQL-{{ts}}","productId":1,"lotSize":500,"manufacturingDate":"2026-09-01","expiryDate":"2028-09-01"}
      """
    Then the HTTP status is 201
    And I capture the response field "id" as "batchId"
    And I capture the response field "batchNumber" as "batchNumber"
    Given I am logged in as "inspector" with password "inspect123"
    And I open the "AQL" tab
    When I fill the form "Record Inspection" and save it:
      | Batch         | {{batchNumber}} |
      | AQL Plan      | AQL-II-1.0      |
      | Defects Found | 3               |
    Then a row on screen shows:
      | {{batchNumber}} |
      | ACCEPT          |
    When I fill the form "Record Inspection" and save it:
      | Batch         | {{batchNumber}} |
      | AQL Plan      | AQL-II-1.0      |
      | Defects Found | 4               |
    Then a row on screen shows:
      | {{batchNumber}} |
      | REJECT          |

  @gmp @severity=critical
  Scenario: QA logs a deviation and closes it with a signature
    When I POST "/api/batches" with body:
      """
      {"batchNumber":"UIDEV-{{ts}}","productId":1,"lotSize":500,"manufacturingDate":"2026-09-01","expiryDate":"2028-09-01"}
      """
    Then the HTTP status is 201
    And I capture the response field "id" as "batchId"
    And I capture the response field "batchNumber" as "batchNumber"
    Given I am logged in as "qa_user" with password "qa123"
    And I open the "Deviations" tab
    When I fill the form "Log Deviation" and save it:
      | Deviation Number | DEV-{{batchNumber}} |
      | Batch            | {{batchNumber}}     |
      | Title            | Weak blister seal   |
      | Severity         | MAJOR               |
      | Description      | Found at start-up   |
    Then I see the notice "Deviation recorded"
    And a row on screen shows:
      | DEV-{{batchNumber}} |
      | MAJOR               |
      | OPEN                |
    When I fill the form "Close and sign" and sign it with "qa123":
      | Open record    | DEV-{{batchNumber}}  |
      | Closure reason | Temperature adjusted |
    Then I see the notice "Closed and signed"
    And a row on screen shows:
      | DEV-{{batchNumber}} |
      | CLOSED              |

  @gmp @severity=critical
  Scenario: A deviation waits for its CAPA
    When I POST "/api/batches" with body:
      """
      {"batchNumber":"UICAP-{{ts}}","productId":1,"lotSize":500,"manufacturingDate":"2026-09-01","expiryDate":"2028-09-01"}
      """
    Then the HTTP status is 201
    And I capture the response field "id" as "batchId"
    And I capture the response field "batchNumber" as "batchNumber"
    When I POST "/api/deviations" with body:
      """
      {"deviationNumber":"DEV-{{batchNumber}}","batchId":{{batchId}},"title":"Weak blister seal","description":"Found at start-up","severity":"MINOR"}
      """
    Then the HTTP status is 201
    Given I am logged in as "qa_user" with password "qa123"
    And I open the "CAPA" tab
    When I fill the form "Log CAPA Action" and save it:
      | Deviation          | DEV-{{batchNumber}}         |
      | Action Type        | PREVENTIVE                  |
      | Action Description | Check seals of {{batchNumber}} |
    Then I see the notice "CAPA action recorded"
    And I open the "Deviations" tab
    When I fill the form "Close and sign" and sign it with "qa123":
      | Open record    | DEV-{{batchNumber}} |
      | Closure reason | Too early           |
    Then I see the notice "open CAPA action(s) first"
    And I open the "CAPA" tab
    When I fill the form "Close and sign" and sign it with "qa123":
      | Open record          | DEV-{{batchNumber}}    |
      | Effectiveness result | No weak seals in 300   |
    Then I see the notice "Closed and signed"
    And a row on screen shows:
      | DEV-{{batchNumber}} |
      | PREVENTIVE          |
      | CLOSED              |

  @gmp @severity=critical
  Scenario: A QA review needs a batch and keeps its decision
    When I POST "/api/batches" with body:
      """
      {"batchNumber":"UIQA-{{ts}}","productId":1,"lotSize":500,"manufacturingDate":"2026-09-01","expiryDate":"2028-09-01"}
      """
    Then the HTTP status is 201
    And I capture the response field "id" as "batchId"
    And I capture the response field "batchNumber" as "batchNumber"
    Given I am logged in as "qa_user" with password "qa123"
    And I open the "QA Review" tab
    When I fill the form "Save QA Review" and save it:
      | Comments | Batch forgotten |
    Then the form "Save QA Review" says "Please select a batch."
    When I fill the form "Save QA Review" and save it:
      | Batch       | {{batchNumber}}    |
      | Review Type | FINAL              |
      | Decision    | FAIL               |
      | Comments    | Label text is wrong |
    Then I see the notice "QA review recorded"
    And a row on screen shows:
      | {{batchNumber}}     |
      | FINAL               |
      | FAIL                |
      | Label text is wrong |

  @gmp @severity=critical
  Scenario: Missing units in a reconciliation ask for an investigation
    When I POST "/api/batches" with body:
      """
      {"batchNumber":"UIREC-{{ts}}","productId":1,"lotSize":500,"manufacturingDate":"2026-09-01","expiryDate":"2028-09-01"}
      """
    Then the HTTP status is 201
    And I capture the response field "id" as "batchId"
    And I capture the response field "batchNumber" as "batchNumber"
    Given I am logged in as "supervisor" with password "super123"
    And I open the "Reconciliation" tab
    When I fill the form "Calculate Reconciliation" and save it:
      | Batch             | {{batchNumber}} |
      | Starting Quantity | 500             |
      | Good Quantity     | 480             |
      | Reject Quantity   | 12              |
      | Unused Quantity   | 9               |
    Then the form "Calculate Reconciliation" says "cannot exceed the Starting Quantity"
    When I fill the form "Calculate Reconciliation" and save it:
      | Unused Quantity | 5 |
    Then a row on screen shows:
      | {{batchNumber}}        |
      | 497                    |
      | INVESTIGATION_REQUIRED |

  @gmp @severity=critical
  Scenario: The screens offer only what the role may do
    Given I am logged in as "operator" with password "operator123"
    And I open the "QA Review" tab
    Then the screen says "Only an inspector, QA" instead of the form
    And I open the "Products" tab
    Then the screen says "Only QA" instead of the form
    When I log out
    Given I am logged in as "inspector" with password "inspect123"
    And I open the "QA Review" tab
    Then the form "Save QA Review" offers only "IPQC" as "Review Type"

  @gmp @severity=critical
  Scenario: A line is cleaned, and somebody else checks it
    Given line 2 is free
    And I am logged in as "operator" with password "operator123"
    And I open the "Cleaning and OEB" tab
    When I fill the form "Record cleaning" and save it:
      | Line   | LINE-02           |
      | Type   | MAJOR             |
      | Method | Vacuumed {{ts}}   |
    Then I see the notice "Cleaning recorded, waiting for a second person"
    When I log out
    Given I am logged in as "supervisor" with password "super123"
    And I open the "Cleaning and OEB" tab
    When I fill the form "Verify and sign" and sign it with "super123":
      | Reason | Visually clean |
    Then I see the notice "Cleaning verified and signed"
    And a row on screen shows:
      | LINE-02  |
      | MAJOR    |
      | VERIFIED |

  @gmp @severity=critical
  Scenario: A failed hourly check shows on screen
    When I POST "/api/batches" with body:
      """
      {"batchNumber":"UIIPC-{{ts}}","productId":1,"lotSize":500,"manufacturingDate":"2026-09-01","expiryDate":"2028-09-01"}
      """
    Then the HTTP status is 201
    And I capture the response field "id" as "batchId"
    And I capture the response field "batchNumber" as "batchNumber"
    Given line 2 is cleared and approved for batch "{{batchId}}"
    When I POST "/api/production/runs" with body:
      """
      {"batchId":{{batchId}},"lineId":2}
      """
    Then the HTTP status is 201
    Given I am logged in as "operator" with password "operator123"
    And I open the "In-Process Checks" tab
    When I fill the form "Save check" and save it:
      | Running line   | {{batchNumber}}  |
      | Seal           | Good             |
      | Print          | Not good         |
      | Expected count | 10               |
      | Counted        | 10               |
    Then I see the notice "Remarks are required"
    When I fill the form "Save check" and save it:
      | Remarks | Expiry date unreadable |
    Then I see the notice "Check failed"
    And a row on screen shows:
      | {{batchNumber}}        |
      | FAIL                   |
      | Expiry date unreadable |
