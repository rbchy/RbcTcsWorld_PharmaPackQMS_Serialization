package com.pharmapack.qms.config;

import org.flywaydb.core.api.configuration.FluentConfiguration;
import org.springframework.boot.autoconfigure.flyway.FlywayConfigurationCustomizer;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.sql.*;

/**
 * Tells Flyway where an existing MySQL database stands the first time it is managed by Flyway.
 * Phases 1-4 are the scripts in database/, loaded by hand; from V5 on Flyway applies every change at startup.
 * A database that already received phase 5 by hand starts at 5, so it is not applied twice.
 */
@Component
@Profile("!desktop")
public class MigrationBaseline implements FlywayConfigurationCustomizer {

    @Override
    public void customize(FluentConfiguration flyway) {
        try (Connection c = flyway.getDataSource().getConnection()) {
            if (!hasTable(c, "material_lots")) {
                throw new IllegalStateException("The database is empty. Load database/schema.sql, seed.sql and the phase 2-4 scripts first (see README, Getting Started).");
            }
            // crew_assignments is the last table phase 5 creates
            flyway.baselineOnMigrate(true).baselineVersion(hasTable(c, "crew_assignments") ? "5" : "4");
        } catch (SQLException e) {
            throw new IllegalStateException("Cannot read the database: " + e.getMessage(), e);
        }
    }

    private static boolean hasTable(Connection c, String name) throws SQLException {
        try (ResultSet rs = c.getMetaData().getTables(c.getCatalog(), null, name, null)) {
            return rs.next();
        }
    }
}
