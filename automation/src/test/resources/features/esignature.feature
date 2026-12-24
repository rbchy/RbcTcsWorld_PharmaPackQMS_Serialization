Feature: Electronic Signatures
 Scenario: Sign a QA decision record
  Given the QMS API is running
  When I POST "/api/esignatures" with body:
    """
    {"entityName":"QAReview","entityId":"1","actionType":"APPROVE","signatureReason":"Automated Cucumber test signature"}
    """
  Then the HTTP status is 201
  And the response body is JSON
  And the response field "username" equals "admin"
  And the response field "entityName" equals "QAReview"
  And the response field "actionType" equals "APPROVE"

 Scenario: A signature requires entityName, entityId and actionType
  Given the QMS API is running
  When I POST "/api/esignatures" with body:
    """
    {"signatureReason":"Missing the required fields"}
    """
  Then the HTTP status is 400

 Scenario: List signatures recorded for an entity
  Given the QMS API is running
  When I GET "/api/esignatures/entity/QAReview/1"
  Then the HTTP status is 200
  And the response body is JSON

 Scenario: List all signatures
  Given the QMS API is running
  When I GET "/api/esignatures"
  Then the HTTP status is 200
  And the response body is JSON

 @gmp @severity=critical @negative
 Scenario: Nothing is signed without the right password
  Given the QMS API is running
  And I sign without a password
  When I POST "/api/esignatures" with body:
    """
    {"entityName":"QAReview","entityId":"1","actionType":"APPROVE"}
    """
  Then the HTTP status is 400
  Given I sign with the password "not-my-password"
  When I POST "/api/esignatures" with body:
    """
    {"entityName":"QAReview","entityId":"1","actionType":"APPROVE"}
    """
  Then the HTTP status is 403
  When I GET "/api/audit-trails"
  Then the list field "actionType" contains "SIGNATURE_REFUSED"

 @gmp @severity=critical @negative
 Scenario: A refused signature leaves the record unchanged
  Given the QMS API is running
  When I POST "/api/pmc/lots" with body:
    """
    {"materialId":1,"supplierId":1,"lotNumber":"SIGN-{{ts}}","quantity":10,"expiryDate":"2028-12-31"}
    """
  Then the HTTP status is 201
  And I capture the response field "id" as "lotId"
  And I capture the response field "lotNumber" as "lotNumber"
  Given I sign with the password "not-my-password"
  When I POST "/api/pmc/lots/{{lotId}}/disposition" with body:
    """
    {"decision":"REJECT","reason":"Damaged on arrival"}
    """
  Then the HTTP status is 403
  When I GET "/api/pmc/lots"
  Then the response field "find { it.lotNumber == '{{lotNumber}}' }.status" equals "QUARANTINE"
