package ado.adomoney.schema;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.stereotype.Component;

import javax.sql.DataSource;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Migra el esquema antes de inicializar Hibernate. SQLite no puede cambiar una
 * clave primaria ni un CHECK con ALTER TABLE, así que las tablas antiguas se
 * reconstruyen dentro de una transacción y sus referencias se traducen a UUID.
 */
@Component
public class SqliteSchemaMigration implements InitializingBean {

    private static final Logger log = LoggerFactory.getLogger(SqliteSchemaMigration.class);
    private static final Set<String> DOMAIN_TABLES = Set.of("periods", "fixed_expenses", "debts", "movements");
    private static final Set<String> SYNC_COLUMNS = Set.of(
            "created_at", "updated_at", "version", "deleted_at", "last_op_id");

    private static final String CREATE_PERIODS = """
            CREATE TABLE IF NOT EXISTS periods (
                id TEXT primary key,
                created_at TEXT not null,
                updated_at TEXT not null,
                version bigint not null,
                deleted_at TEXT,
                last_op_id TEXT not null,
                start_date date not null,
                end_date date not null
            )
            """;

    private static final String CREATE_FIXED_EXPENSES = """
            CREATE TABLE IF NOT EXISTS fixed_expenses (
                id TEXT primary key,
                created_at TEXT not null,
                updated_at TEXT not null,
                version bigint not null,
                deleted_at TEXT,
                last_op_id TEXT not null,
                description varchar(255) not null,
                original_amount numeric(38,18) not null,
                currency varchar(10) not null check (currency in ('COP','USD','EUR')),
                category_id TEXT,
                due_day INTEGER,
                icon varchar(20) not null,
                sort_order INTEGER not null
            )
            """;

    private static final String CREATE_DEBTS = """
            CREATE TABLE IF NOT EXISTS debts (
                id TEXT primary key,
                created_at TEXT not null,
                updated_at TEXT not null,
                version bigint not null,
                deleted_at TEXT,
                last_op_id TEXT not null,
                description varchar(255) not null,
                original_amount numeric(38,18) not null,
                currency varchar(10) not null check (currency in ('COP','USD','EUR')),
                exchange_rate_cop_per_usd numeric(38,18),
                amount_cop numeric(38,2) not null
            )
            """;

    private static final String CREATE_MOVEMENTS = """
            CREATE TABLE IF NOT EXISTS movements (
                id TEXT primary key,
                created_at TEXT not null,
                updated_at TEXT not null,
                version bigint not null,
                deleted_at TEXT,
                last_op_id TEXT not null,
                type varchar(20) not null check (type in ('EXPENSE','INCOME')),
                date date,
                description varchar(255) not null,
                original_amount numeric(38,18) not null,
                currency varchar(10) not null check (currency in ('COP','USD','EUR')),
                exchange_rate_cop_per_usd numeric(38,18),
                amount_cop numeric(38,2) not null,
                period_id TEXT,
                fixed_expense_id TEXT,
                category_id TEXT
            )
            """;

    private static final String CREATE_CATEGORIES = """
            CREATE TABLE IF NOT EXISTS categories (
                id TEXT primary key,
                created_at TEXT not null,
                updated_at TEXT not null,
                version bigint not null,
                deleted_at TEXT,
                last_op_id TEXT not null,
                name varchar(40) not null,
                icon varchar(20) not null
            )
            """;

    private static final List<String> SYNC_SCHEMA_STATEMENTS = List.of(
            """
                    CREATE TABLE IF NOT EXISTS sync_change_log (
                        seq integer primary key autoincrement,
                        entity varchar(40) not null,
                        entity_id TEXT not null,
                        op_type varchar(10) not null,
                        payload TEXT not null,
                        origin_device_id TEXT,
                        created_at TEXT not null
                    )
                    """,
            """
                    CREATE TABLE IF NOT EXISTS sync_operations (
                        op_id TEXT primary key,
                        device_id TEXT not null,
                        request_hash varchar(64) not null,
                        response_json TEXT not null,
                        created_at TEXT not null
                    )
                    """,
            """
                    CREATE TABLE IF NOT EXISTS sync_devices (
                        device_id TEXT primary key,
                        device_name varchar(100) not null,
                        token_hash varchar(64) not null unique,
                        paired_at TEXT not null,
                        last_seen_at TEXT,
                        last_sync_at TEXT,
                        last_pulled_seq bigint not null default 0,
                        pending_outbox integer not null default 0,
                        app_version varchar(50),
                        revoked_at TEXT
                    )
                    """,
            """
                    CREATE TABLE IF NOT EXISTS sync_settings (
                        setting_key varchar(100) primary key,
                        setting_value TEXT not null
                    )
                    """);

    private final DataSource dataSource;

    public SqliteSchemaMigration(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    @Override
    public void afterPropertiesSet() throws Exception {
        migrate();
    }

    void migrate() throws SQLException {
        try (Connection connection = dataSource.getConnection()) {
            migrate(connection);
        }
    }

    private void migrate(Connection connection) throws SQLException {
        boolean backupRequired = DOMAIN_TABLES.stream().anyMatch(table -> needsMigration(connection, table));
        boolean categoryBackupRequired = !backupRequired && needsCategorySchema(connection);
        boolean dueDayBackupRequired = !backupRequired && !categoryBackupRequired && needsDueDaySchema(connection);
        boolean iconBackupRequired = !backupRequired && !categoryBackupRequired && !dueDayBackupRequired
                && needsIconSchema(connection);
        boolean sortOrderBackupRequired = !backupRequired && !categoryBackupRequired && !dueDayBackupRequired
                && !iconBackupRequired && needsSortOrderSchema(connection);
        if (backupRequired) {
            backupDatabase(connection, "pre-sync");
        } else if (categoryBackupRequired) {
            backupDatabase(connection, "pre-categories");
        } else if (dueDayBackupRequired) {
            backupDatabase(connection, "pre-due-day");
        } else if (iconBackupRequired) {
            backupDatabase(connection, "pre-fixed-expense-icon");
        } else if (sortOrderBackupRequired) {
            backupDatabase(connection, "pre-fixed-expense-order");
        }

        boolean autoCommit = connection.getAutoCommit();
        connection.setAutoCommit(false);
        try {
            Map<String, String> periodIds = existingIds(connection, "periods");
            boolean rebuiltFixedExpenses = needsMigration(connection, "fixed_expenses");
            Map<String, String> fixedExpenseIds = existingIds(connection, "fixed_expenses");
            Map<String, String> debtIds = existingIds(connection, "debts");
            Map<String, String> movementIds = existingIds(connection, "movements");
            Instant migrationTime = Instant.now();

            migrateTable(connection, "periods", CREATE_PERIODS, periodIds, Map.of(), Map.of(), migrationTime);
            migrateTable(connection, "fixed_expenses", CREATE_FIXED_EXPENSES,
                    fixedExpenseIds, Map.of(), Map.of(), migrationTime);
            migrateTable(connection, "debts", CREATE_DEBTS,
                    debtIds, Map.of(), Map.of(), migrationTime);
            migrateTable(connection, "movements", CREATE_MOVEMENTS,
                    movementIds, periodIds, fixedExpenseIds, migrationTime);

            try (Statement statement = connection.createStatement()) {
                statement.execute(CREATE_PERIODS);
                statement.execute(CREATE_FIXED_EXPENSES);
                statement.execute(CREATE_DEBTS);
                statement.execute(CREATE_MOVEMENTS);
                for (String sql : SYNC_SCHEMA_STATEMENTS) {
                    statement.execute(sql);
                }
                statement.execute(CREATE_CATEGORIES);
            }
            addColumnIfMissing(connection, "movements", "category_id", "TEXT");
            addColumnIfMissing(connection, "fixed_expenses", "category_id", "TEXT");
            addColumnIfMissing(connection, "fixed_expenses", "due_day", "INTEGER");
            addIconColumnIfMissing(connection);
            fillMissingIcons(connection);
            boolean addedSortOrder = addSortOrderColumnIfMissing(connection);
            if (rebuiltFixedExpenses || addedSortOrder) {
                assignSortOrdersByCreatedAt(connection);
            }
            connection.commit();
        } catch (SQLException exception) {
            connection.rollback();
            throw exception;
        } finally {
            connection.setAutoCommit(autoCommit);
        }
    }

    private void migrateTable(
            Connection connection,
            String table,
            String createSql,
            Map<String, String> ownIds,
            Map<String, String> periodIds,
            Map<String, String> fixedExpenseIds,
            Instant migrationTime) throws SQLException {
        if (!needsMigration(connection, table)) {
            return;
        }

        String quotedTable = quote(table);
        String stagingTable = table + "__legacy_sync";
        String quotedStagingTable = quote(stagingTable);
        try (Statement statement = connection.createStatement()) {
            statement.execute("ALTER TABLE " + quotedTable + " RENAME TO " + quotedStagingTable);
            statement.execute(createSql);
        }

        List<String> newColumns = columns(connection, table);
        List<String> oldColumns = columns(connection, stagingTable);
        String columnList = String.join(", ", newColumns.stream().map(this::quote).toList());
        String placeholders = String.join(", ", newColumns.stream().map(ignored -> "?").toList());
        String insertSql = "INSERT INTO " + quotedTable + " (" + columnList + ") VALUES (" + placeholders + ")";

        try (Statement select = connection.createStatement();
             ResultSet rows = select.executeQuery("SELECT * FROM " + quotedStagingTable + " ORDER BY id");
             PreparedStatement insert = connection.prepareStatement(insertSql)) {
            int rowNumber = 0;
            while (rows.next()) {
                String oldId = rows.getString("id");
                String rowTimestamp = migrationTime.plusMillis(rowNumber++).toString();
                int parameter = 1;
                for (String column : newColumns) {
                    switch (column) {
                        case "id" -> insert.setString(parameter++, ownIds.get(oldId));
                        case "period_id" -> insert.setString(parameter++, reference(periodIds, rows.getString(column)));
                        case "fixed_expense_id" ->
                                insert.setString(parameter++, reference(fixedExpenseIds, rows.getString(column)));
                        case "created_at", "updated_at" -> insert.setString(parameter++,
                                oldColumns.contains(column) ? rows.getString(column) : rowTimestamp);
                        case "version" -> insert.setLong(parameter++,
                                oldColumns.contains(column) ? rows.getLong(column) : 1L);
                        case "deleted_at" -> insert.setString(parameter++,
                                oldColumns.contains(column) ? rows.getString(column) : null);
                        case "last_op_id" -> insert.setString(parameter++,
                                oldColumns.contains(column) ? rows.getString(column) : migrationOperation(table, oldId));
                        case "icon" -> insert.setString(parameter++,
                                oldColumns.contains(column) && rows.getString(column) != null
                                        && !rows.getString(column).isBlank()
                                        ? rows.getString(column)
                                        : "REPEAT");
                        case "sort_order" -> insert.setInt(parameter++,
                                oldColumns.contains(column) ? rows.getInt(column) : 0);
                        default -> insert.setString(parameter++,
                                oldColumns.contains(column) ? rows.getString(column) : null);
                    }
                }
                insert.executeUpdate();
            }
        }

        try (Statement statement = connection.createStatement()) {
            statement.execute("DROP TABLE " + quotedStagingTable);
        }
        log.info("Tabla '{}' migrada a UUID y metadatos de sincronización", table);
    }

    private Map<String, String> existingIds(Connection connection, String table) throws SQLException {
        Map<String, String> ids = new LinkedHashMap<>();
        if (tableSql(connection, table) == null) {
            return ids;
        }
        boolean migrate = needsMigration(connection, table);
        try (Statement statement = connection.createStatement();
             ResultSet rows = statement.executeQuery("SELECT id FROM " + quote(table) + " ORDER BY id")) {
            while (rows.next()) {
                String oldId = rows.getString(1);
                ids.put(oldId, migrate ? migratedId(table, oldId) : oldId);
            }
        }
        return ids;
    }

    private String reference(Map<String, String> ids, String oldId) throws SQLException {
        if (oldId == null) {
            return null;
        }
        String migrated = ids.get(oldId);
        if (migrated == null) {
            throw new SQLException("No se encontró la referencia legacy " + oldId + " durante la migración");
        }
        return migrated;
    }

    private boolean needsMigration(Connection connection, String table) {
        try {
            String tableSql = tableSql(connection, table);
            if (tableSql == null) {
                return false;
            }
            List<String> columns = columns(connection, table);
            if (!columns.containsAll(SYNC_COLUMNS) || !"TEXT".equalsIgnoreCase(columnType(connection, table, "id"))) {
                return true;
            }
            String upperSql = tableSql.toUpperCase();
            return upperSql.contains("CURRENCY") && upperSql.contains("CHECK") && !upperSql.contains("'EUR'");
        } catch (SQLException exception) {
            throw new IllegalStateException("No se pudo inspeccionar la tabla " + table, exception);
        }
    }

    private String columnType(Connection connection, String table, String column) throws SQLException {
        try (Statement statement = connection.createStatement();
             ResultSet resultSet = statement.executeQuery("PRAGMA table_info(" + quote(table) + ")")) {
            while (resultSet.next()) {
                if (column.equals(resultSet.getString("name"))) {
                    return resultSet.getString("type");
                }
            }
            return null;
        }
    }

    private String migratedId(String table, String oldId) {
        if (isUuid(oldId)) {
            return oldId;
        }
        return UUID.nameUUIDFromBytes((table + ":" + oldId).getBytes(StandardCharsets.UTF_8)).toString();
    }

    private String migrationOperation(String table, String oldId) {
        return UUID.nameUUIDFromBytes(("migration:" + table + ":" + oldId).getBytes(StandardCharsets.UTF_8))
                .toString();
    }

    private boolean isUuid(String value) {
        try {
            UUID.fromString(value);
            return true;
        } catch (IllegalArgumentException exception) {
            return false;
        }
    }

    private boolean needsIconSchema(Connection connection) {
        try {
            return tableSql(connection, "fixed_expenses") != null
                    && !columns(connection, "fixed_expenses").contains("icon");
        } catch (SQLException exception) {
            throw new IllegalStateException("No se pudo inspeccionar el esquema de iconos", exception);
        }
    }

    private boolean needsSortOrderSchema(Connection connection) {
        try {
            return tableSql(connection, "fixed_expenses") != null
                    && !columns(connection, "fixed_expenses").contains("sort_order");
        } catch (SQLException exception) {
            throw new IllegalStateException("No se pudo inspeccionar el esquema de orden", exception);
        }
    }

    private boolean needsDueDaySchema(Connection connection) {
        try {
            return tableSql(connection, "fixed_expenses") != null
                    && !columns(connection, "fixed_expenses").contains("due_day");
        } catch (SQLException exception) {
            throw new IllegalStateException("No se pudo inspeccionar el esquema de vencimiento", exception);
        }
    }

    private boolean needsCategorySchema(Connection connection) {
        try {
            if (tableSql(connection, "categories") == null) {
                return true;
            }
            return tableSql(connection, "movements") != null
                    && !columns(connection, "movements").contains("category_id")
                    || tableSql(connection, "fixed_expenses") != null
                    && !columns(connection, "fixed_expenses").contains("category_id");
        } catch (SQLException exception) {
            throw new IllegalStateException("No se pudo inspeccionar el esquema de categorías", exception);
        }
    }

    private void addIconColumnIfMissing(Connection connection) throws SQLException {
        if (tableSql(connection, "fixed_expenses") == null
                || columns(connection, "fixed_expenses").contains("icon")) {
            return;
        }
        try (Statement statement = connection.createStatement()) {
            // SQLite exige un DEFAULT al añadir una columna NOT NULL.
            statement.execute(
                    "ALTER TABLE \"fixed_expenses\" ADD COLUMN \"icon\" varchar(20) NOT NULL DEFAULT 'REPEAT'");
        }
        log.info("Columna 'fixed_expenses.icon' añadida");
    }

    private void fillMissingIcons(Connection connection) throws SQLException {
        if (tableSql(connection, "fixed_expenses") == null
                || !columns(connection, "fixed_expenses").contains("icon")) {
            return;
        }
        try (Statement statement = connection.createStatement()) {
            statement.executeUpdate(
                    "UPDATE \"fixed_expenses\" SET \"icon\" = 'REPEAT' WHERE \"icon\" IS NULL OR trim(\"icon\") = ''");
        }
    }

    private boolean addSortOrderColumnIfMissing(Connection connection) throws SQLException {
        if (tableSql(connection, "fixed_expenses") == null
                || columns(connection, "fixed_expenses").contains("sort_order")) {
            return false;
        }
        try (Statement statement = connection.createStatement()) {
            statement.execute(
                    "ALTER TABLE \"fixed_expenses\" ADD COLUMN \"sort_order\" INTEGER NOT NULL DEFAULT 0");
        }
        log.info("Columna 'fixed_expenses.sort_order' añadida");
        return true;
    }

    /** Conserva el orden visible actual, que hasta ahora seguía {@code created_at}. */
    private void assignSortOrdersByCreatedAt(Connection connection) throws SQLException {
        if (tableSql(connection, "fixed_expenses") == null
                || !columns(connection, "fixed_expenses").contains("sort_order")) {
            return;
        }
        List<String> ids = new ArrayList<>();
        try (Statement statement = connection.createStatement();
             ResultSet rows = statement.executeQuery(
                     "SELECT id FROM \"fixed_expenses\" ORDER BY created_at ASC, id ASC")) {
            while (rows.next()) {
                ids.add(rows.getString(1));
            }
        }
        try (PreparedStatement update = connection.prepareStatement(
                "UPDATE \"fixed_expenses\" SET \"sort_order\" = ? WHERE id = ?")) {
            for (int index = 0; index < ids.size(); index++) {
                update.setInt(1, index);
                update.setString(2, ids.get(index));
                update.executeUpdate();
            }
        }
        log.info("Orden estable asignado a {} gastos fijos", ids.size());
    }

    private void addColumnIfMissing(Connection connection, String table, String column, String type)
            throws SQLException {
        if (tableSql(connection, table) == null || columns(connection, table).contains(column)) {
            return;
        }
        try (Statement statement = connection.createStatement()) {
            statement.execute("ALTER TABLE " + quote(table) + " ADD COLUMN " + quote(column) + " " + type);
        }
        log.info("Columna '{}.{}' añadida", table, column);
    }

    private void backupDatabase(Connection connection, String label) throws SQLException {
        if (!connection.getAutoCommit()) {
            log.warn("No se creó respaldo previo porque la conexión ya tiene una transacción activa");
            return;
        }
        String databaseFile = databaseFile(connection);
        if (databaseFile == null || databaseFile.isBlank() || ":memory:".equals(databaseFile)) {
            return;
        }
        Path source = Path.of(databaseFile).toAbsolutePath();
        if (!Files.isRegularFile(source)) {
            return;
        }
        String timestamp = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss")
                .withZone(ZoneOffset.UTC)
                .format(Instant.now());
        Path backup = source.resolveSibling(source.getFileName() + "." + label + "-" + timestamp + ".db");
        try (Statement statement = connection.createStatement()) {
            statement.execute("VACUUM INTO " + sqlString(backup.toString()));
        }
        log.info("Respaldo previo a la migración ({}) creado en {}", label, backup);
    }

    private String databaseFile(Connection connection) throws SQLException {
        try (Statement statement = connection.createStatement();
             ResultSet resultSet = statement.executeQuery("PRAGMA database_list")) {
            while (resultSet.next()) {
                if ("main".equals(resultSet.getString("name"))) {
                    return resultSet.getString("file");
                }
            }
            return null;
        }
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

    private String sqlString(String value) {
        return "'" + value.replace("'", "''") + "'";
    }

    private String quote(String identifier) {
        return "\"" + identifier.replace("\"", "\"\"") + "\"";
    }
}
