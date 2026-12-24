package com.pharmapack.automation.steps;

import io.cucumber.java.Before;
import io.cucumber.java.en.*;
import io.restassured.RestAssured;
import io.restassured.response.Response;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

public class ApiSteps {

    private static final String BASE = "http://localhost:8080";

    Response r;
    final Map<String, Object> ctx = new HashMap<>();
    private String authToken;
    /** Sent with every request; only signed actions read it. */
    private String signPassword;

    /**
     * The API now requires a Bearer token on every /api/** endpoint except /api/auth/login
     * (see backend SecurityConfig). Logging in as the demo "admin" account here, once per
     * scenario, keeps every existing feature file working unchanged — no .feature file needs
     * to know about auth at all; get()/postWithBody() attach the token automatically below.
     */
    @Before
    public void login() {
        Response loginResponse = RestAssured.given()
                .contentType("application/json")
                .body("{\"username\":\"admin\",\"password\":\"admin123\"}")
                .post(BASE + "/api/auth/login");
        assertEquals(200, loginResponse.statusCode(),
                "Could not log in as the demo admin user before the scenario — is the backend up and seeded? Response: " + loginResponse.getBody().asString());
        authToken = loginResponse.jsonPath().getString("token");
        assertNotNull(authToken, "Login succeeded but no token was returned");
        signPassword = "admin123";
    }

    @Given("the QMS API is running")
    public void running() {
        r = authed(RestAssured.given()).get(BASE + "/api/products");
        assertEquals(200, r.statusCode(), "The API is not answering: " + r.getBody().asString());
    }

    @Given("the API is running")
    public void apiRunning() { running(); }

    @When("I GET {string}")
    public void get(String path) { r = authed(RestAssured.given()).get(BASE + resolve(path)); }

    @When("I GET {string} without authentication")
    public void getWithoutAuth(String path) { r = RestAssured.get(BASE + resolve(path)); }

    @When("I request products")
    public void requestProducts() { r = authed(RestAssured.given()).get(BASE + "/api/products"); }

    @When("I POST {string} with body:")
    public void postWithBody(String path, String body) {
        r = authed(RestAssured.given().contentType("application/json").body(resolve(body))).post(BASE + resolve(path));
    }

    @When("I PATCH {string} with body:")
    public void patchWithBody(String path, String body) {
        r = authed(RestAssured.given().contentType("application/json").body(resolve(body))).patch(BASE + resolve(path));
    }

    @When("I PUT {string} with body:")
    public void putWithBody(String path, String body) {
        r = authed(RestAssured.given().contentType("application/json").body(resolve(body))).put(BASE + resolve(path));
    }

    /** For role checks: the role is refused before the empty body is looked at. */
    @When("I send {word} {string} without data")
    public void sendWithoutData(String method, String path) {
        r = authed(RestAssured.given().contentType("application/json").body("{}")).request(method, BASE + resolve(path));
    }

    /** Lives here because only this class knows the captured values. */
    @When("I choose the captured batch {string} for shipper tracking")
    public void chooseShipperBatch(String batchNumber) {
        new com.pharmapack.automation.pages.ShipperPage(com.pharmapack.automation.ui.DriverManager.get()).choose(resolve(batchNumber));
    }

    @When("I set the yield limits of the captured product {string} to {string} and {string}")
    public void setLimits(String product, String min, String max) {
        new com.pharmapack.automation.pages.ProductsPage(com.pharmapack.automation.ui.DriverManager.get()).setLimits(resolve(product), min, max, "Validation report 12");
    }

    @Then("the product list shows {string} for the captured product {string}")
    public void productRow(String text, String product) {
        new com.pharmapack.automation.pages.ProductsPage(com.pharmapack.automation.ui.DriverManager.get()).waitForProductRow(resolve(product), text);
    }

    private com.pharmapack.automation.pages.FormPage form(String button) {
        return new com.pharmapack.automation.pages.FormPage(com.pharmapack.automation.ui.DriverManager.get(), button);
    }

    /** One row per field: label, value. The form is named by its button. */
    @When("I fill the form {string} and save it:")
    public void fillForm(String button, io.cucumber.datatable.DataTable fields) {
        fields.asLists().forEach(f -> form(button).fill(f.get(0), resolve(f.get(1))));
        form(button).press();
    }

    @When("I fill the form {string} and sign it with {string}:")
    public void fillAndSign(String button, String password, io.cucumber.datatable.DataTable fields) {
        fillForm(button, fields);
        form(button).sign(password);
    }

    @Then("the form {string} says {string}")
    public void formSays(String button, String text) { form(button).waitForFieldError(text); }

    @Then("a row on screen shows:")
    public void rowShows(io.cucumber.datatable.DataTable texts) {
        new com.pharmapack.automation.pages.ListPage(com.pharmapack.automation.ui.DriverManager.get()).waitForRow(texts.asList().stream().map(this::resolve).toList());
    }

    @When("I choose the captured batch {string} for labels")
    public void chooseLabels(String batchNumber) {
        new com.pharmapack.automation.pages.LabelsPage(com.pharmapack.automation.ui.DriverManager.get()).choose(resolve(batchNumber));
    }

    @When("I choose the captured batch {string} for lot closing")
    public void chooseLot(String batchNumber) {
        new com.pharmapack.automation.pages.LotClosingPage(com.pharmapack.automation.ui.DriverManager.get()).choose(resolve(batchNumber));
    }

    /** Role checks: the rest of the scenario runs as this user instead of admin. */
    @Given("I use the API as {string} with password {string}")
    public void useApiAs(String user, String password) {
        Response login = RestAssured.given().contentType("application/json")
                .body("{\"username\":\"" + resolve(user) + "\",\"password\":\"" + password + "\"}").post(BASE + "/api/auth/login");
        assertEquals(200, login.statusCode(), "Could not log in as " + user + ": " + login.asString());
        authToken = login.jsonPath().getString("token");
        signPassword = password;
    }

    @When("somebody tries {int} wrong passwords for {string}")
    public void wrongPasswords(int times, String user) {
        for (int i = 0; i < times; i++) {
            r = RestAssured.given().contentType("application/json").body("{\"username\":\"" + resolve(user) + "\",\"password\":\"guess-" + i + "\"}").post(BASE + "/api/auth/login");
        }
    }

    @Given("I sign with the password {string}")
    public void signWith(String password) { signPassword = password; }

    @Given("I sign without a password")
    public void signWithoutPassword() { signPassword = null; }

    @When("I GET {string} with the token {string}")
    public void getWithToken(String path, String token) {
        r = RestAssured.given().header("Authorization", "Bearer " + resolve(token)).get(BASE + resolve(path));
    }

    /** Lives here because only this class knows the captured values. */
    @When("I log in as the captured user {string} with password {string}")
    public void uiLogin(String user, String password) {
        new com.pharmapack.automation.pages.LoginPage(com.pharmapack.automation.ui.DriverManager.get()).open().loginAs(resolve(user), password);
    }

    /** Recorded by the current user, checked by somebody else. Says nothing when the line still runs: the clearance reports that. */
    @Given("line {int} is cleaned and checked")
    public void lineIsCleaned(int lineId) {
        postWithBody("/api/cleanings", "{\"lineId\":" + lineId + ",\"type\":\"MAJOR\",\"method\":\"Cleaned by the test setup\"}");
        if (r.statusCode() != 201) return;
        String id = r.jsonPath().getString("id"), token = authToken, password = signPassword;
        if ("qa_user".equals(r.jsonPath().getString("cleanedByUsername"))) useApiAs("supervisor", "super123");
        else useApiAs("qa_user", "qa123");
        postWithBody("/api/cleanings/" + id + "/verification", "{\"decision\":\"VERIFY\",\"reason\":\"Visually clean\"}");
        status(200);
        authToken = token;
        signPassword = password;
    }

    @Given("employee {string} has every training since {string}")
    public void fullyTrained(String employeeId, String day) {
        java.util.List<Object> courses = authed(RestAssured.given()).get(BASE + "/api/training/courses").jsonPath().getList("findAll { it.status == 'ACTIVE' }.id");
        for (Object course : courses) {
            postWithBody("/api/training/sessions", "{\"courseId\":" + course + ",\"trainedOn\":\"" + day + "\",\"passed\":true,\"employeeIds\":[" + employeeId + "]}");
            status(201);
        }
    }

    /** Sends the whole checklist, every item PASS, as the current user. */
    @When("I perform a line clearance on line {int} for batch {string}")
    public void performClearance(int lineId, String batch) {
        lineIsCleaned(lineId);
        java.util.List<String> codes = authed(RestAssured.given()).get(BASE + "/api/line-clearances/checklist").jsonPath().getList("code");
        String checks = codes.stream().map(c -> "{\"code\":\"" + c + "\",\"result\":\"PASS\"}").collect(java.util.stream.Collectors.joining(","));
        postWithBody("/api/line-clearances", "{\"batchId\":" + batch + ",\"lineId\":" + lineId + ",\"checks\":[" + checks + "]}");
    }

    /** Finishes whatever an earlier scenario left running on the line, accepting an open handover first. */
    @Given("line {int} is free")
    public void lineIsFree(int lineId) {
        String token = authToken, password = signPassword;
        java.util.List<Object> running = authed(RestAssured.given()).get(BASE + "/api/production/runs").jsonPath()
                .getList("findAll { it.lineId == " + lineId + " && it.status == 'IN_PROGRESS' }.id");
        for (Object run : running) {
            java.util.List<Object> waiting = authed(RestAssured.given()).get(BASE + "/api/shift-handovers").jsonPath()
                    .getList("findAll { it.runId == " + run + " && it.status == 'PENDING' }.id");
            for (Object h : waiting) {
                useApiAs("inspector", "inspect123");
                postWithBody("/api/shift-handovers/" + h + "/accept", "{}");
                status(200);
                authToken = token;
                signPassword = password;
            }
            postWithBody("/api/production/runs/" + run + "/finish", "{\"remarks\":\"Finished by the test setup\"}");
            status(200);
        }
    }

    /** Performed by the current user, approved by qa_user; the scenario then goes on as the current user. */
    @Given("line {int} is cleared and approved for batch {string}")
    public void clearedAndApproved(int lineId, String batch) {
        lineIsFree(lineId);
        performClearance(lineId, batch);
        status(201);
        String id = r.jsonPath().getString("id");
        String token = authToken, password = signPassword;
        useApiAs("qa_user", "qa123");
        postWithBody("/api/line-clearances/" + id + "/decision", "{\"decision\":\"APPROVE\",\"reason\":\"Checked at the line\"}");
        status(200);
        authToken = token;
        signPassword = password;
    }

    @Then("the HTTP status is {int}")
    public void status(int code) { assertEquals(code, r.statusCode(), "Response body was: " + r.getBody().asString()); }

    @Then("the response body is JSON")
    public void json() { assertTrue(r.contentType().contains("json")); }

    @Then("the response is successful")
    public void successful() { assertTrue(r.statusCode() >= 200 && r.statusCode() < 300, "Expected a 2xx response but got " + r.statusCode()); }

    @Then("the response field {string} equals {string}")
    public void fieldEquals(String field, String expected) {
        Object v = r.jsonPath().get(resolve(field));
        assertEquals(resolve(expected), String.valueOf(v), "Field '" + field + "' — response body was: " + r.getBody().asString());
    }

    @Then("the response field {string} equals the number {string}")
    public void fieldEqualsNumber(String field, String expected) {
        Object v = r.jsonPath().get(field);
        assertNotNull(v, "Missing field '" + field + "' — response body was: " + r.getBody().asString());
        assertEquals(0, new java.math.BigDecimal(String.valueOf(v)).compareTo(new java.math.BigDecimal(expected)),
                "Field '" + field + "' was " + v + ", expected " + expected);
    }

    @Then("the list field {string} contains {string}")
    public void listContains(String field, String expected) {
        java.util.List<Object> values = r.jsonPath().getList(field);
        assertNotNull(values, "No list at '" + field + "' — response body was: " + r.getBody().asString());
        assertTrue(values.stream().map(String::valueOf).anyMatch(resolve(expected)::equals),
                "Expected '" + resolve(expected) + "' in " + field + " = " + values);
    }

    @Then("the response is a list of at least {int} item(s)")
    public void listSize(int min) {
        java.util.List<Object> items = r.jsonPath().getList("$");
        assertNotNull(items, "Response is not a JSON list: " + r.getBody().asString());
        assertTrue(items.size() >= min, "Expected at least " + min + " items, got " + items.size());
    }

    @Then("the response field {string} is present")
    public void fieldPresent(String field) {
        assertNotNull(r.jsonPath().get(field), "Expected field '" + field + "' to be present — response body was: " + r.getBody().asString());
    }

    @Then("I capture the response field {string} as {string}")
    public void capture(String field, String name) {
        Object v = r.jsonPath().get(field);
        assertNotNull(v, "Cannot capture missing field '" + field + "' — response body was: " + r.getBody().asString());
        ctx.put(name, v);
    }

    /** An .xlsx file is a zip of XML parts; the text of all cells is in xl/sharedStrings.xml. */
    @Then("the response is an Excel file that contains {string}")
    public void excelContains(String expected) throws java.io.IOException {
        status(200);
        try (var zip = new java.util.zip.ZipInputStream(new java.io.ByteArrayInputStream(r.asByteArray()))) {
            for (var part = zip.getNextEntry(); part != null; part = zip.getNextEntry()) {
                if (!part.getName().equals("xl/sharedStrings.xml")) continue;
                String text = new String(zip.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
                assertTrue(text.contains(">" + resolve(expected) + "<"), "No cell with '" + resolve(expected) + "' in the workbook");
                return;
            }
        }
        fail("The response is not an Excel workbook");
    }

    @Then("the report has a row {string} with {string} in column {string}")
    public void reportRow(String key, String expected, String column) {
        int c = r.jsonPath().getList("columns.name").indexOf(column);
        assertTrue(c >= 0, "No column '" + column + "' in " + r.jsonPath().getList("columns.name"));
        java.util.List<java.util.List<Object>> rows = r.jsonPath().getList("rows");
        var row = rows.stream().filter(x -> x.contains(resolve(key))).findFirst().orElseThrow(() -> new AssertionError("No row for " + resolve(key)));
        assertEquals(expected, String.valueOf(row.get(c)), "Row was " + row);
    }

    @Then("the report has no row {string}")
    public void noReportRow(String key) {
        java.util.List<java.util.List<Object>> rows = r.jsonPath().getList("rows");
        assertTrue(rows.stream().noneMatch(x -> x.contains(resolve(key))), "Unexpected row for " + resolve(key));
    }

    /** Replaces {{ts}} with the current epoch millis (for unique values) and {{name}} with any previously captured field. */
    private String resolve(String body) {
        String out = body.replace("{{ts}}", String.valueOf(System.currentTimeMillis()));
        for (Map.Entry<String, Object> e : ctx.entrySet()) {
            out = out.replace("{{" + e.getKey() + "}}", String.valueOf(e.getValue()));
        }
        return out;
    }

    private io.restassured.specification.RequestSpecification authed(io.restassured.specification.RequestSpecification spec) {
        if (signPassword != null) spec = spec.header("X-Signature-Password", signPassword);
        return authToken == null ? spec : spec.header("Authorization", "Bearer " + authToken);
    }
}
