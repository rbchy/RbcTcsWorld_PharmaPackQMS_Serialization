Feature: User administration
  Administrators manage users; every user keeps a password that nobody else knows, because it signs records.

  Background:
    Given the QMS API is running

  @gmp @severity=critical @regression
  Scenario: A new user replaces the temporary password before anything else
    When I POST "/api/users" with body:
      """
      {"username":"user-{{ts}}","fullName":"New Colleague","email":"new@example.com","roles":["OPERATOR"],"password":"Temporary1"}
      """
    Then the HTTP status is 201
    And I capture the response field "id" as "newId"
    And I capture the response field "username" as "newUser"
    And the response field "mustChangePassword" equals "true"
    Given I use the API as "{{newUser}}" with password "Temporary1"
    When I GET "/api/batches"
    Then the HTTP status is 403
    When I POST "/api/auth/change-password" with body:
      """
      {"currentPassword":"Temporary1","newPassword":"MyOwnSecret2"}
      """
    Then the HTTP status is 200
    When I GET "/api/batches"
    Then the HTTP status is 401
    Given I use the API as "{{newUser}}" with password "MyOwnSecret2"
    When I GET "/api/batches"
    Then the HTTP status is 200

  @gmp @severity=critical @regression
  Scenario: A disabled user is out at once
    When I POST "/api/users" with body:
      """
      {"username":"user-{{ts}}","fullName":"New Colleague","email":"new@example.com","roles":["QA"],"password":"Temporary1"}
      """
    Then the HTTP status is 201
    And I capture the response field "id" as "newId"
    And I capture the response field "username" as "newUser"
    When I POST "/api/auth/login" with body:
      """
      {"username":"{{newUser}}","password":"Temporary1"}
      """
    Then the HTTP status is 200
    And I capture the response field "token" as "newToken"
    When I GET "/api/auth/me" with the token "{{newToken}}"
    Then the HTTP status is 200
    When I PATCH "/api/users/{{newId}}/status" with body:
      """
      {"status":"INACTIVE","reason":"Left the company"}
      """
    Then the HTTP status is 200
    When I GET "/api/auth/me" with the token "{{newToken}}"
    Then the HTTP status is 401
    When I POST "/api/auth/login" with body:
      """
      {"username":"{{newUser}}","password":"Temporary1"}
      """
    Then the HTTP status is 401

  @gmp @severity=critical @negative
  Scenario: A viewer reads but changes nothing
    When I POST "/api/users" with body:
      """
      {"username":"user-{{ts}}","fullName":"New Colleague","email":"new@example.com","roles":["VIEWER"],"password":"Temporary1"}
      """
    Then the HTTP status is 201
    And I capture the response field "id" as "newId"
    And I capture the response field "username" as "newUser"
    Given I use the API as "{{newUser}}" with password "Temporary1"
    When I POST "/api/auth/change-password" with body:
      """
      {"currentPassword":"Temporary1","newPassword":"MyOwnSecret2"}
      """
    Then the HTTP status is 200
    Given I use the API as "{{newUser}}" with password "MyOwnSecret2"
    When I GET "/api/batches"
    Then the HTTP status is 200
    When I POST "/api/batches" with body:
      """
      {"batchNumber":"VIEW-{{ts}}","productId":1,"lotSize":10}
      """
    Then the HTTP status is 403

  @gmp @severity=critical @negative
  Scenario: Only an administrator manages users, and not the own access
    When I GET "/api/auth/me"
    Then I capture the response field "userId" as "myId"
    When I PATCH "/api/users/{{myId}}/status" with body:
      """
      {"status":"INACTIVE","reason":"Mistake"}
      """
    Then the HTTP status is 409
    When I POST "/api/users" with body:
      """
      {"username":"weak-{{ts}}","fullName":"Weak","roles":["QA"],"password":"short"}
      """
    Then the HTTP status is 400
    Given I use the API as "qa_user" with password "qa123"
    When I GET "/api/users"
    Then the HTTP status is 403

  @gmp @severity=critical @regression
  Scenario: Five wrong passwords lock a user until an administrator unlocks
    When I POST "/api/users" with body:
      """
      {"username":"user-{{ts}}","fullName":"New Colleague","email":"new@example.com","roles":["OPERATOR"],"password":"Temporary1"}
      """
    Then the HTTP status is 201
    And I capture the response field "id" as "newId"
    And I capture the response field "username" as "newUser"
    When somebody tries 4 wrong passwords for "{{newUser}}"
    Then the HTTP status is 401
    When somebody tries 1 wrong passwords for "{{newUser}}"
    Then the HTTP status is 423
    When I POST "/api/auth/login" with body:
      """
      {"username":"{{newUser}}","password":"Temporary1"}
      """
    Then the HTTP status is 423
    When I POST "/api/users/{{newId}}/unlock" with body:
      """
      {}
      """
    Then the HTTP status is 200
    When I POST "/api/users/{{newId}}/unlock" with body:
      """
      {}
      """
    Then the HTTP status is 409
    When I POST "/api/auth/login" with body:
      """
      {"username":"{{newUser}}","password":"Temporary1"}
      """
    Then the HTTP status is 200
    When I GET "/api/audit-trails"
    Then the list field "actionType" contains "USER_LOCKED"
