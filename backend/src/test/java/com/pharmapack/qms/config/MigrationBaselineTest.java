package com.pharmapack.qms.config;

import org.flywaydb.core.api.configuration.FluentConfiguration;
import org.h2.jdbcx.JdbcDataSource;
import org.junit.jupiter.api.*;

import java.sql.*;

import static org.junit.jupiter.api.Assertions.*;

class MigrationBaselineTest {

    private final JdbcDataSource db = new JdbcDataSource();
    private Connection open;

    @BeforeEach
    void setUp() throws SQLException {
        db.setURL("jdbc:h2:mem:baseline;MODE=MySQL;DATABASE_TO_LOWER=TRUE");
        open = db.getConnection(); // keeps the in-memory database alive
    }

    @AfterEach
    void tearDown() throws SQLException { open.close(); }

    private void table(String name) throws SQLException {
        try (Statement s = open.createStatement()) { s.execute("CREATE TABLE " + name + "(id INT)"); }
    }

    private String baseline() {
        FluentConfiguration flyway = new FluentConfiguration().dataSource(db);
        new MigrationBaseline().customize(flyway);
        assertTrue(flyway.isBaselineOnMigrate());
        return flyway.getBaselineVersion().getVersion();
    }

    @Test
    void aPhase4DatabaseStillGetsPhase5() throws SQLException {
        table("material_lots");
        assertEquals("4", baseline());
    }

    @Test
    void phase5AppliedByHandIsNotRepeated() throws SQLException {
        table("material_lots");
        table("crew_assignments");
        assertEquals("5", baseline());
    }

    @Test
    void anEmptyDatabaseIsRefusedWithInstructions() {
        assertTrue(assertThrows(IllegalStateException.class, this::baseline).getMessage().contains("schema.sql"));
    }
}
