package ado.adomoney.schema;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.sqlite.SQLiteDataSource;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SqliteSchemaMigrationTest {

    @TempDir
    Path tempDir;

    @Test
    void migratesLegacyRowsToUuidAndExpandsCurrencyCheck() throws Exception {
        SQLiteDataSource dataSource = dataSource(tempDir.resolve("legacy.db"));
        createLegacySchema(dataSource);
        insertLegacyRows(dataSource);

        try (Connection connection = dataSource.getConnection();
             Statement statement = connection.createStatement()) {
            assertThrows(SQLException.class, () -> statement.executeUpdate(
                    "UPDATE movements SET currency = 'EUR' WHERE id = 7"));
        }

        new SqliteSchemaMigration(dataSource).migrate();
        String movementId;
        try (Connection connection = dataSource.getConnection();
             Statement statement = connection.createStatement()) {
            statement.executeUpdate("UPDATE movements SET currency = 'EUR'");
            statement.executeUpdate("UPDATE debts SET currency = 'EUR'");
            statement.executeUpdate("UPDATE fixed_expenses SET currency = 'EUR'");

            assertEquals(1, count(statement, "periods"));
            assertEquals(1, count(statement, "movements"));
            assertEquals(1, count(statement, "debts"));
            assertEquals(1, count(statement, "fixed_expenses"));

            try (ResultSet resultSet = statement.executeQuery("""
                    SELECT m.id, m.period_id, p.id, m.fixed_expense_id, f.id,
                           m.created_at, m.updated_at, m.version, m.last_op_id, m.amount_cop
                    FROM movements m
                    JOIN periods p ON p.id = m.period_id
                    JOIN fixed_expenses f ON f.id = m.fixed_expense_id
                    """)) {
                assertTrue(resultSet.next());
                movementId = resultSet.getString(1);
                assertEquals(36, movementId.length());
                assertEquals(resultSet.getString(3), resultSet.getString(2));
                assertEquals(resultSet.getString(5), resultSet.getString(4));
                assertNotNull(resultSet.getString(6));
                assertNotNull(resultSet.getString(7));
                assertEquals(1L, resultSet.getLong(8));
                assertNotNull(resultSet.getString(9));
                assertEquals(0, resultSet.getBigDecimal(10)
                        .compareTo(new java.math.BigDecimal("400000.00")));
                assertFalse(resultSet.next());
            }
        }

        // La migración es idempotente y no vuelve a asignar IDs.
        new SqliteSchemaMigration(dataSource).migrate();
        try (Connection connection = dataSource.getConnection();
             Statement statement = connection.createStatement();
             ResultSet resultSet = statement.executeQuery("SELECT id FROM movements")) {
            assertTrue(resultSet.next());
            assertEquals(movementId, resultSet.getString(1));
        }
    }

    @Test
    void assignsTheSameUuidForTheSameLegacyDatabaseContents() throws Exception {
        SQLiteDataSource first = dataSource(tempDir.resolve("first.db"));
        SQLiteDataSource second = dataSource(tempDir.resolve("second.db"));
        createLegacySchema(first);
        createLegacySchema(second);
        insertLegacyRows(first);
        insertLegacyRows(second);

        new SqliteSchemaMigration(first).migrate();
        new SqliteSchemaMigration(second).migrate();

        assertEquals(singleId(first, "movements"), singleId(second, "movements"));
        assertEquals(singleId(first, "periods"), singleId(second, "periods"));
        assertEquals(singleId(first, "fixed_expenses"), singleId(second, "fixed_expenses"));
    }

    private void insertLegacyRows(SQLiteDataSource dataSource) throws SQLException {
        try (Connection connection = dataSource.getConnection();
             Statement statement = connection.createStatement()) {
            statement.executeUpdate("INSERT INTO periods (id, start_date, end_date) VALUES (1, '2026-11-27', '2026-12-10')");
            statement.executeUpdate("INSERT INTO fixed_expenses"
                    + " (id, currency, description, original_amount)"
                    + " VALUES (1, 'USD', 'Gasto fijo viejo', 10)");
            statement.executeUpdate("INSERT INTO movements"
                    + " (id, amount_cop, currency, description, original_amount, type, period_id, fixed_expense_id)"
                    + " VALUES (7, 400000.00, 'USD', 'Movimiento viejo', 100, 'EXPENSE', 1, 1)");
            statement.executeUpdate("INSERT INTO debts"
                    + " (id, amount_cop, currency, description, original_amount)"
                    + " VALUES (2, 4000000.00, 'USD', 'Deuda vieja', 1000)");
        }
    }

    private String singleId(SQLiteDataSource dataSource, String table) throws SQLException {
        try (Connection connection = dataSource.getConnection();
             Statement statement = connection.createStatement();
             ResultSet resultSet = statement.executeQuery("SELECT id FROM " + table)) {
            assertTrue(resultSet.next());
            return resultSet.getString(1);
        }
    }

    private SQLiteDataSource dataSource(Path database) {
        SQLiteDataSource dataSource = new SQLiteDataSource();
        dataSource.setUrl("jdbc:sqlite:" + database);
        return dataSource;
    }

    private void createLegacySchema(SQLiteDataSource dataSource) throws SQLException {
        try (Connection connection = dataSource.getConnection();
             Statement statement = connection.createStatement()) {
            statement.execute("""
                    CREATE TABLE periods (
                        id integer primary key autoincrement,
                        start_date date not null,
                        end_date date not null
                    )
                    """);
            statement.execute("""
                    CREATE TABLE movements (
                        id integer primary key autoincrement,
                        amount_cop numeric(38,2) not null,
                        currency varchar(10) not null check (currency in ('COP','USD')),
                        date date,
                        description varchar(255) not null,
                        exchange_rate_cop_per_usd numeric(38,18),
                        original_amount numeric(38,18) not null,
                        type varchar(20) not null check (type in ('EXPENSE','INCOME')),
                        period_id bigint,
                        fixed_expense_id bigint
                    )
                    """);
            statement.execute("""
                    CREATE TABLE fixed_expenses (
                        id integer,
                        currency varchar(10) not null check ((currency in ('COP','USD'))),
                        description varchar(255) not null,
                        original_amount numeric(38,18) not null,
                        primary key (id)
                    )
                    """);
            statement.execute("""
                    CREATE TABLE debts (
                        id integer,
                        amount_cop numeric(38,2) not null,
                        currency varchar(10) not null check ((currency in ('COP','USD'))),
                        description varchar(255) not null,
                        exchange_rate_cop_per_usd numeric(38,18),
                        original_amount numeric(38,18) not null,
                        primary key (id)
                    )
                    """);
        }
    }

    private int count(Statement statement, String table) throws SQLException {
        try (ResultSet resultSet = statement.executeQuery("SELECT COUNT(*) FROM " + table)) {
            resultSet.next();
            return resultSet.getInt(1);
        }
    }
}
