package ado.adomoney.schema;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * SQLite no permite modificar un CHECK existente con ALTER TABLE. Las bases
 * creadas antes de soportar EUR conservan el constraint currency IN ('COP','USD'),
 * así que aquí se reconstruyen las tablas afectadas cuando hace falta.
 */
@Component
public class SqliteSchemaMigration implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(SqliteSchemaMigration.class);

    private static final List<String> CURRENCY_TABLES = List.of("movements", "debts", "fixed_expenses");

    private static final Pattern CURRENCY_CHECK = Pattern.compile(
            "check\\s*\\(\\s*\\(?\\s*currency\\s+in\\s*\\([^)]*\\)\\s*\\)?\\s*\\)",
            Pattern.CASE_INSENSITIVE);

    private static final String EXPANDED_CURRENCY_CHECK = "check (currency in ('COP','USD','EUR'))";

    private final DataSource dataSource;

    public SqliteSchemaMigration(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    @Override
    public void run(ApplicationArguments args) throws SQLException {
        migrate();
    }

    void migrate() throws SQLException {
        try (Connection connection = dataSource.getConnection()) {
            migrate(connection);
        }
    }

    private void migrate(Connection connection) throws SQLException {
        boolean autoCommit = connection.getAutoCommit();
        connection.setAutoCommit(false);
        try {
            boolean changed = false;
            for (String table : CURRENCY_TABLES) {
                changed |= migrateTable(connection, table);
            }
            if (changed) {
                connection.commit();
            } else {
                connection.rollback();
            }
        } catch (SQLException exception) {
            connection.rollback();
            throw exception;
        } finally {
            connection.setAutoCommit(autoCommit);
        }
    }

    private boolean migrateTable(Connection connection, String table) throws SQLException {
        String tableSql = tableSql(connection, table);
        if (tableSql == null) {
            return false;
        }

        Matcher matcher = CURRENCY_CHECK.matcher(tableSql);
        if (!matcher.find() || matcher.group().toUpperCase(Locale.ROOT).contains("'EUR'")) {
            return false;
        }

        String expandedSql = matcher.replaceFirst(Matcher.quoteReplacement(EXPANDED_CURRENCY_CHECK));
        List<String> columns = columns(connection, table);
        String quotedTable = quote(table);
        String stagingTable = quote(table + "__before_eur");
        Long sequence = sequenceValue(connection, table);

        try (Statement statement = connection.createStatement()) {
            statement.execute("ALTER TABLE " + quotedTable + " RENAME TO " + stagingTable);
            statement.execute(expandedSql);

            String columnList = String.join(", ", columns.stream().map(this::quote).toList());
            statement.execute("INSERT INTO " + quotedTable + " (" + columnList + ")"
                    + " SELECT " + columnList + " FROM " + stagingTable);
            statement.execute("DROP TABLE " + stagingTable);

            if (sequence != null) {
                int updated = statement.executeUpdate("UPDATE sqlite_sequence SET seq = " + sequence
                        + " WHERE name = '" + table + "'");
                if (updated == 0) {
                    statement.execute("INSERT INTO sqlite_sequence (name, seq) VALUES ('"
                            + table + "', " + sequence + ")");
                }
            }
        }

        log.info("Tabla '{}' migrada para admitir la moneda EUR", table);
        return true;
    }

    private String tableSql(Connection connection, String table) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT sql FROM sqlite_master WHERE type = 'table' AND name = ?")) {
            statement.setString(1, table);
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next() ? resultSet.getString(1) : null;
            }
        }
    }

    private List<String> columns(Connection connection, String table) throws SQLException {
        List<String> columns = new ArrayList<>();
        try (Statement statement = connection.createStatement();
             ResultSet resultSet = statement.executeQuery("PRAGMA table_info(" + quote(table) + ")")) {
            while (resultSet.next()) {
                columns.add(resultSet.getString("name"));
            }
        }
        return columns;
    }

    private Long sequenceValue(Connection connection, String table) throws SQLException {
        if (!tableExists(connection, "sqlite_sequence")) {
            return null;
        }
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT seq FROM sqlite_sequence WHERE name = ?")) {
            statement.setString(1, table);
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next() ? resultSet.getLong(1) : null;
            }
        }
    }

    private boolean tableExists(Connection connection, String table) throws SQLException {
        return tableSql(connection, table) != null;
    }

    private String quote(String identifier) {
        return "\"" + identifier.replace("\"", "\"\"") + "\"";
    }
}
