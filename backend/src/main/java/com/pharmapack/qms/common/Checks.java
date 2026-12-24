package com.pharmapack.qms.common;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;

/** Request checks shared by the modules: a bad value is 400, a broken business rule is 409. */
public final class Checks {

    private Checks() {}

    public static <T> T required(T value, String field) {
        if (value == null || value instanceof String s && s.isBlank()) {
            throw new IllegalArgumentException(field + " is required");
        }
        return value;
    }

    public static String oneOf(String value, String field, String... allowed) {
        if (!java.util.List.of(allowed).contains(required(value, field))) {
            throw new IllegalArgumentException(field + " must be one of: " + String.join(", ", allowed));
        }
        return value;
    }

    public static BigDecimal positive(BigDecimal value, String field) {
        if (required(value, field).signum() <= 0) throw new IllegalArgumentException(field + " must be greater than zero");
        return value;
    }

    /** Missing counts as zero; negative is refused. */
    public static BigDecimal notNegative(BigDecimal value, String field) {
        if (value == null) return BigDecimal.ZERO;
        if (value.signum() < 0) throw new IllegalArgumentException(field + " must not be negative");
        return value;
    }

    public static ResponseStatusException conflict(String message) {
        return new ResponseStatusException(HttpStatus.CONFLICT, message);
    }
}
