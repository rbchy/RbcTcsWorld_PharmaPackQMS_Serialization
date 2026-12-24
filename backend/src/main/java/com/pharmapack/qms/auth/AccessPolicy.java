package com.pharmapack.qms.auth;

import org.springframework.http.HttpMethod;

import java.util.List;

import static org.springframework.http.HttpMethod.*;

/**
 * Which roles may send which change. This is the only place where that is decided per address: SecurityConfig applies the
 * rules and refuses every change that has none, and AccessPolicyTest fails as soon as an endpoint is missing here.
 * Services add the rules that depend on the record itself, for example that nobody approves an own line clearance.
 */
public final class AccessPolicy {

    private static final String[] ADMIN = {"ADMIN"};
    private static final String[] QUALITY = {"QA", "ADMIN"};
    private static final String[] INSPECTION = {"INSPECTOR", "QA", "ADMIN"};
    /** Line leaders and planners. */
    private static final String[] LEAD = {"SUPERVISOR", "QA", "ADMIN"};
    /** Everyone who works on the line. */
    private static final String[] FLOOR = {"OPERATOR", "SUPERVISOR", "QA", "ADMIN"};
    /** Everyone but VIEWER, who only reads. */
    private static final String[] STAFF = {"OPERATOR", "SUPERVISOR", "INSPECTOR", "QA", "ADMIN"};

    public record Rule(HttpMethod method, String path, String... roles) {}

    public static final List<Rule> RULES = List.of(
            // master data
            new Rule(POST, "/api/products", QUALITY),
            new Rule(PUT, "/api/products/{id}", QUALITY),
            new Rule(DELETE, "/api/products/{id}", QUALITY),
            new Rule(PUT, "/api/products/{id}/yield-limits", QUALITY),
            new Rule(PUT, "/api/products/{id}/oeb", QUALITY),
            new Rule(PUT, "/api/master/lines/{id}/max-oeb", QUALITY),
            new Rule(POST, "/api/master/materials", LEAD),
            new Rule(POST, "/api/master/equipment", LEAD),
            new Rule(POST, "/api/master/lines", LEAD),
            new Rule(POST, "/api/suppliers", LEAD),
            new Rule(PATCH, "/api/suppliers/{id}/qualification", QUALITY),
            // planning
            new Rule(POST, "/api/batches", LEAD),
            new Rule(PATCH, "/api/batches/{id}/status", LEAD),
            new Rule(POST, "/api/packaging-orders", LEAD),
            new Rule(POST, "/api/workforce/employees", LEAD),
            new Rule(POST, "/api/workforce/assignments", LEAD),
            new Rule(POST, "/api/training/courses", QUALITY),
            new Rule(PATCH, "/api/training/courses/{id}/status", QUALITY),
            new Rule(POST, "/api/training/sessions", LEAD),
            // packaging material
            new Rule(POST, "/api/pmc/lots", FLOOR),
            new Rule(POST, "/api/pmc/lots/{id}/inspections", STAFF),
            new Rule(POST, "/api/pmc/lots/{id}/disposition", QUALITY),
            new Rule(POST, "/api/pmc/lots/{id}/issue", FLOOR),
            new Rule(POST, "/api/pmc/lots/{id}/return", FLOOR),
            new Rule(POST, "/api/pmc/lots/{id}/reconcile", FLOOR),
            // the line
            new Rule(POST, "/api/cleanings", FLOOR),
            new Rule(POST, "/api/cleanings/{id}/verification", LEAD),   // after OEB 4 and 5: QA only, see CleaningService
            new Rule(POST, "/api/line-clearances", FLOOR),
            new Rule(POST, "/api/line-clearances/{id}/decision", QUALITY),
            new Rule(POST, "/api/production/runs", FLOOR),
            new Rule(POST, "/api/production/runs/{id}/finish", FLOOR),
            new Rule(POST, "/api/production/entries", FLOOR),
            new Rule(POST, "/api/in-process-checks", STAFF),
            new Rule(POST, "/api/shift-handovers", FLOOR),
            new Rule(POST, "/api/shift-handovers/{id}/accept", FLOOR),
            new Rule(PUT, "/api/shipper-tracking/{batchId}/plan", LEAD),
            new Rule(POST, "/api/shipper-tracking/logs", FLOOR),
            new Rule(POST, "/api/shipper-tracking/logs/{id}/correction", FLOOR),
            new Rule(POST, "/api/labels/{batchId}/shippers", FLOOR),
            new Rule(POST, "/api/labels/{batchId}/pallets", FLOOR),
            new Rule(POST, "/api/labels/pallets/{id}/correction", FLOOR),
            new Rule(POST, "/api/labels/pallets/{id}/print", FLOOR),
            new Rule(POST, "/api/line/start", FLOOR),
            new Rule(POST, "/api/line/stop", STAFF),
            new Rule(POST, "/api/line/fault", STAFF),
            new Rule(POST, "/api/line/emergency-stop", STAFF),   // anyone who sees a danger
            new Rule(PUT, "/api/line/devices/{name}", LEAD),
            new Rule(POST, "/api/serialization/commission", FLOOR),
            new Rule(POST, "/api/serialization/aggregate", FLOOR),
            new Rule(POST, "/api/serialization/print/{serialNumber}", FLOOR),
            new Rule(POST, "/api/serialization/verify", STAFF),
            new Rule(POST, "/api/serialization/commission/{serialNumber}", FLOOR),
            new Rule(POST, "/api/serialization/decommission", STAFF),
            // quality
            new Rule(POST, "/api/aql/inspections", INSPECTION),
            new Rule(POST, "/api/qa-reviews", INSPECTION),   // FINAL and LINE_CLEARANCE: QA only, see QAReviewController
            new Rule(POST, "/api/deviations", STAFF),
            new Rule(POST, "/api/deviations/{id}/close", QUALITY),
            new Rule(POST, "/api/capa", LEAD),
            new Rule(POST, "/api/capa/{id}/close", QUALITY),
            new Rule(POST, "/api/reconciliations", LEAD),
            new Rule(POST, "/api/lot-closings/{batchId}/close", LEAD),
            new Rule(POST, "/api/lot-closings/{batchId}/reopen", QUALITY),
            new Rule(POST, "/api/batch-records/{batchId}/release", QUALITY),
            new Rule(POST, "/api/esignatures", STAFF),
            // administration
            new Rule(POST, "/api/users", ADMIN),
            new Rule(PUT, "/api/users/{id}", ADMIN),
            new Rule(PATCH, "/api/users/{id}/status", ADMIN),
            new Rule(POST, "/api/users/{id}/unlock", ADMIN),
            new Rule(POST, "/api/users/{id}/reset-password", ADMIN),
            new Rule(POST, "/api/demo/batch", ADMIN));

    private AccessPolicy() {}
}
