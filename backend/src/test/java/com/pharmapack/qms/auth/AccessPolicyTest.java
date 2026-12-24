package com.pharmapack.qms.auth;

import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.context.annotation.ClassPathScanningCandidateComponentProvider;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.core.type.filter.AnnotationTypeFilter;
import org.springframework.web.bind.annotation.*;

import java.lang.reflect.Method;
import java.util.*;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

/** Reads the endpoints from the controllers themselves, so a new one without a rule fails the build. */
class AccessPolicyTest {

    private static String shape(String path) { return path.replaceAll("\\{[^}]+}", "{}"); }

    private static Set<String> changesInControllers() throws ClassNotFoundException {
        var scanner = new ClassPathScanningCandidateComponentProvider(false);
        scanner.addIncludeFilter(new AnnotationTypeFilter(RestController.class));
        Set<String> found = new TreeSet<>();
        for (var bean : scanner.findCandidateComponents("com.pharmapack.qms")) {
            Class<?> type = Class.forName(bean.getBeanClassName());
            RequestMapping base = AnnotatedElementUtils.findMergedAnnotation(type, RequestMapping.class);
            String prefix = base == null || base.path().length == 0 ? "" : base.path()[0];
            for (Method m : type.getDeclaredMethods()) {
                RequestMapping mapping = AnnotatedElementUtils.findMergedAnnotation(m, RequestMapping.class);
                if (mapping == null) continue;
                String[] paths = mapping.path().length == 0 ? new String[]{""} : mapping.path();
                assertTrue(mapping.method().length > 0, m + " answers every method; name the one it needs");
                for (RequestMethod method : mapping.method()) {
                    if (method == RequestMethod.GET) continue;
                    for (String path : paths) found.add(method + " " + shape(prefix + path));
                }
            }
        }
        found.removeIf(e -> e.contains(" /api/auth/"));   // open: login, and the own password
        return found;
    }

    private static Set<String> rules() {
        return AccessPolicy.RULES.stream().map(r -> r.method() + " " + shape(r.path())).collect(Collectors.toCollection(TreeSet::new));
    }

    private static List<String> rolesFor(String rule) {
        return AccessPolicy.RULES.stream().filter(r -> (r.method() + " " + shape(r.path())).equals(rule))
                .findFirst().map(r -> List.of(r.roles())).orElseThrow();
    }

    @Test
    void everyChangeHasExactlyOneRuleAndNoRuleIsLeftOver() throws ClassNotFoundException {
        Set<String> endpoints = changesInControllers();
        assertTrue(endpoints.size() > 50, "The scan found only " + endpoints);
        assertEquals(endpoints, rules());
        assertEquals(AccessPolicy.RULES.size(), rules().size(), "One address has two rules");
    }

    @Test
    void everyRuleNamesKnownRolesAndNeverTheViewer() {
        Set<String> known = Set.of("ADMIN", "QA", "SUPERVISOR", "OPERATOR", "INSPECTOR");
        for (var r : AccessPolicy.RULES) {
            assertTrue(known.containsAll(List.of(r.roles())), r.path());
            assertTrue(List.of(r.roles()).contains("ADMIN"), r.path());
        }
    }

    @ParameterizedTest(name = "{0} belongs to the quality unit")
    @CsvSource({"POST /api/batch-records/{}/release", "POST /api/line-clearances/{}/decision", "POST /api/pmc/lots/{}/disposition",
            "PUT /api/products/{}/yield-limits", "PATCH /api/suppliers/{}/qualification", "POST /api/deviations/{}/close",
            "POST /api/capa/{}/close", "POST /api/lot-closings/{}/reopen", "DELETE /api/products/{}"})
    void decisionsOnQualityAreForQaOnly(String rule) {
        assertEquals(List.of("QA", "ADMIN"), rolesFor(rule));
    }

    @Test
    void everyoneOnTheFloorCanStopTheLineAndReportADeviation() {
        for (String rule : List.of("POST /api/line/emergency-stop", "POST /api/deviations")) {
            assertTrue(rolesFor(rule).containsAll(List.of("OPERATOR", "SUPERVISOR", "INSPECTOR", "QA")), rule);
        }
    }
}
