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
import static org.junit.jupiter.api.Assertions.assertThrows;

class SqliteSchemaMigrationTest {

    @TempDir
    Path tempDir;

    @Test
    void expandsCurrencyCheckWithoutLosingRows() throws Exception {
        SQLiteDataSource dataSource = dataSource(tempDir.resolve("legacy.db"));
        createLegacySchema(dataSource);

        try (Connection connection = dataSource.getConnection();
             Statement statement = connection.createStatement()) {
            statement.executeUpdate("INSERT INTO movements"
                    + " (amount_cop, currency, description, original_amount, type)"
                    + " VALUES (400000.00, 'USD', 'Movimiento viejo', 100, 'EXPENSE')");
            statement.executeUpdate("INSERT INTO debts"
                    + " (amount_cop, currency, description, original_amount)"
                    + " VALUES (4000000.00, 'USD', 'Deuda vieja', 1000)");
            statement.executeUpdate("INSERT INTO fixed_expenses"
                    + " (currency, description, original_amount)"
                    + " VALUES ('USD', 'Gasto fijo viejo', 10)");

            assertThrows(SQLException.class, () -> statement.executeUpdate("INSERT INTO movements"
                    + " (amount_cop, currency, description, original_amount, type)"
                    + " VALUES (390000.00, 'EUR', 'Deuda Marisol', 400, 'EXPENSE')"));
        }

        new SqliteSchemaMigration(dataSource).migrate();
        // Una segunda ejecución no debe tocar nada.
        new SqliteSchemaMigration(dataSource).migrate();

        try (Connection connection = dataSource.getConnection();
             Statement statement = connection.createStatement()) {
            statement.executeUpdate("INSERT INTO movements"
                    + " (amount_cop, currency, description, original_amount, type)"
                    + " VALUES (390000.00, 'EUR', 'Deuda Marisol', 400, 'EXPENSE')");
            statement.executeUpdate("INSERT INTO debts"
                    + " (amount_cop, currency, description, original_amount, exchange_rate_cop_per_usd)"
                    + " VALUES (1560000.00, 'EUR', 'Deuda Marisol', 400, 3900)");
            statement.executeUpdate("INSERT INTO fixed_expenses"
                    + " (currency, description, original_amount)"
                    + " VALUES ('EUR', 'Gasto fijo en euros', 20)");

            assertEquals(2, count(statement, "movements"));
            assertEquals(2, count(statement, "debts"));
            assertEquals(2, count(statement, "fixed_expenses"));

            try (ResultSet resultSet = statement.executeQuery(
                    "SELECT currency FROM movements ORDER BY id")) {
                resultSet.next();
                assertEquals("USD", resultSet.getString(1));
                resultSet.next();
                assertEquals("EUR", resultSet.getString(1));
            }
        }
    }

    @Test
    void preservesAutoincrementSequenceWhenTableWasEmptied() throws Exception {
        SQLiteDataSource dataSource = dataSource(tempDir.resolve("sequence.db"));
        createLegacySchema(dataSource);

        try (Connection connection = dataSource.getConnection();
             Statement statement = connection.createStatement()) {
            statement.executeUpdate("INSERT INTO movements"
                    + " (id, amount_cop, currency, description, original_amount, type)"
                    + " VALUES (7, 1000.00, 'COP', 'Borrado', 1000, 'EXPENSE')");
            statement.executeUpdate("DELETE FROM movements");
        }

        new SqliteSchemaMigration(dataSource).migrate();

        try (Connection connection = dataSource.getConnection();
             Statement statement = connection.createStatement()) {
            statement.executeUpdate("INSERT INTO movements"
                    + " (amount_cop, currency, description, original_amount, type)"
                    + " VALUES (390000.00, 'EUR', 'Nueva', 400, 'EXPENSE')");

            try (ResultSet resultSet = statement.executeQuery(
                    "SELECT id FROM movements WHERE description = 'Nueva'")) {
                resultSet.next();
                assertEquals(8L, resultSet.getLong(1));
            }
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
