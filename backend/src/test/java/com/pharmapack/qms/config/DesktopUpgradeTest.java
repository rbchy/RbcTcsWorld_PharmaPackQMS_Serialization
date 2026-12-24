package com.pharmapack.qms.config;

import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.MigrationVersion;
import org.h2.jdbcx.JdbcDataSource;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.sql.*;

import static org.junit.jupiter.api.Assertions.*;

/** The first desktop edition (September 2026) stopped at migration 2. Its database file must open in the current edition with all data. */
class DesktopUpgradeTest {

    @TempDir
    Path folder;
    private JdbcDataSource db;

    @BeforeEach
    void anOldDatabaseFileWithData() throws SQLException {
        db = new JdbcDataSource();
        // the options of application-desktop.properties
        db.setURL("jdbc:h2:file:" + folder.resolve("qms") + ";MODE=MySQL;DATABASE_TO_LOWER=TRUE;CASE_INSENSITIVE_IDENTIFIERS=TRUE;NON_KEYWORDS=VALUE,KEY,YEAR,MONTH,DAY");
        db.setUser("sa");
        db.setPassword("");
        Flyway.configure().dataSource(db).locations("classpath:db/desktop").target(MigrationVersion.fromVersion("2")).load().migrate();
        run("INSERT INTO products(product_code,product_name) VALUES('OLD-1','Kept Product')");
        run("INSERT INTO batches(batch_number,product_id,lot_size,batch_status) SELECT 'OLD-BATCH',id,750,'PACKAGING_IN_PROGRESS' FROM products WHERE product_code='OLD-1'");
    }

    private Flyway current() {
        return Flyway.configure().dataSource(db).locations("classpath:db/desktop", "classpath:db/common").load();
    }

    private void run(String sql) throws SQLException {
        try (Connection c = db.getConnection(); Statement s = c.createStatement()) { s.execute(sql); }
    }

    private String value(String sql) throws SQLException {
        try (Connection c = db.getConnection(); Statement s = c.createStatement(); ResultSet r = s.executeQuery(sql)) {
            assertTrue(r.next(), sql);
            return r.getString(1);
        }
    }

    @Test
    void theOldDataIsKeptAndTheNewTablesArrive() throws SQLException {
        assertTrue(current().migrate().success);

        assertEquals("Kept Product", value("SELECT product_name FROM products WHERE product_code='OLD-1'"));
        assertEquals("PACKAGING_IN_PROGRESS", value("SELECT batch_status FROM batches WHERE batch_number='OLD-BATCH'"));
        assertNull(value("SELECT yield_min FROM products WHERE product_code='OLD-1'"), "An old product starts with the general yield limits");
        assertEquals("0", value("SELECT COUNT(*) FROM lot_closings"));
        assertEquals("5", value("SELECT COUNT(*) FROM users WHERE username IN ('admin','qa_user','supervisor','operator','inspector')"));
    }

    @Test
    void aSecondStartChangesNothing() {
        current().migrate();
        assertEquals(0, current().migrate().migrationsExecuted);
        assertTrue(current().validateWithResult().validationSuccessful);
    }
}
