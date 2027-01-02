package ado.adomoney.fixedexpense;

import ado.adomoney.AdoMoneyApplication;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;

import java.math.BigDecimal;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Arranca la app sobre un archivo temporal. Nunca usa {@code backend/data/ado-money.db}.
 */
class SortOrderMigrationTest {

    @TempDir
    Path tempDir;

    private Path database;
    private String url;

    @BeforeEach
    void setUp() {
        database = tempDir.resolve("sample.db");
        url = "jdbc:sqlite:" + database;
    }

    @Test
    void assignsStableOrderWithoutChangingAmountsOnALegacyDatabase() throws Exception {
        createLegacyDatabase();
        assertMigratedWithoutLosingBusinessData();
        assertEquals(List.of("Arriendo", "Spotify"), rows(
                "SELECT description FROM fixed_expenses ORDER BY sort_order ASC, created_at ASC, id ASC"));
    }

    @Test
    void addsSortOrderOnAnAlreadyMigratedDatabaseAndKeepsALaterReorder() throws Exception {
        createLegacyDatabase();
        startApp(context -> { });
        execute("ALTER TABLE fixed_expenses DROP COLUMN sort_order");
        execute("DELETE FROM sync_settings WHERE setting_key = 'fixed_expenses.sort_order_changelog_backfill'");
        execute("""
                UPDATE sync_change_log
                SET payload = replace(payload, ',"sortOrder":0', '')
                WHERE entity = 'fixedExpense'
                """);
        execute("""
                UPDATE sync_change_log
                SET payload = replace(payload, ',"sortOrder":1', '')
                WHERE entity = 'fixedExpense'
                """);

        assertMigratedWithoutLosingBusinessData();
        assertTrue(Integer.parseInt(rows(
                "SELECT COUNT(*) FROM sync_change_log WHERE payload LIKE '%\"sortOrder\"%' AND entity = 'fixedExpense'")
                .getFirst()) > 0);

        execute("""
                UPDATE fixed_expenses SET sort_order = 1 WHERE description = 'Arriendo'
                """);
        execute("""
                UPDATE fixed_expenses SET sort_order = 0 WHERE description = 'Spotify'
                """);
        startApp(context -> assertEquals(
                List.of("Spotify", "Arriendo"),
                context.getBean(FixedExpenseRepository.class)
                        .findByDeletedAtIsNullOrderBySortOrderAscCreatedAtAsc()
                        .stream()
                        .map(FixedExpense::getDescription)
                        .toList()));
        assertEquals(List.of("Spotify", "Arriendo"), rows(
                "SELECT description FROM fixed_expenses ORDER BY sort_order ASC, id ASC"));
    }

    private void assertMigratedWithoutLosingBusinessData() throws SQLException {
        List<String> before = businessRows();
        startApp(context -> {
            assertEquals(2, context.getBean(FixedExpenseRepository.class).count());
            List<FixedExpense> ordered = context.getBean(FixedExpenseRepository.class)
                    .findByDeletedAtIsNullOrderBySortOrderAscCreatedAtAsc();
            assertEquals(List.of("Arriendo", "Spotify"), ordered.stream().map(FixedExpense::getDescription).toList());
            assertEquals(0, ordered.get(0).getSortOrder());
            assertEquals(1, ordered.get(1).getSortOrder());
            ordered.forEach(fixedExpense -> {
                assertEquals(FixedExpenseIcon.REPEAT, fixedExpense.getIcon());
                assertEquals(null, fixedExpense.getDueDay());
            });
        });
        assertEquals(before, businessRows());
        assertEquals(List.of("0", "1"), rows("SELECT sort_order FROM fixed_expenses ORDER BY sort_order"));
        assertEquals(List.of("ok"), rows("PRAGMA integrity_check"));
        assertTrue(columns("fixed_expenses").contains("sort_order"));
        assertTrue(columns("fixed_expenses").contains("icon"));
        assertTrue(columns("fixed_expenses").contains("due_day"));

        startApp(context -> assertEquals(2, context.getBean(FixedExpenseRepository.class).count()));
        assertEquals(before, businessRows());
    }

    private List<String> businessRows() {
        List<String> rows = new ArrayList<>();
        rows.addAll(prefixed("m", """
                SELECT description, original_amount, currency, exchange_rate_cop_per_usd, amount_cop
                FROM movements ORDER BY description
                """));
        rows.addAll(prefixed("f", """
                SELECT description, original_amount, currency
                FROM fixed_expenses ORDER BY description
                """));
        rows.addAll(prefixed("d", """
                SELECT description, original_amount, currency, exchange_rate_cop_per_usd, amount_cop
                FROM debts ORDER BY description
                """));
        return rows;
    }

    private void createLegacyDatabase() throws SQLException {
        execute(
                "CREATE TABLE debts (id integer, amount_cop numeric(38,2) not null, currency varchar(10) not null check ((currency in ('COP','USD','EUR'))), description varchar(255) not null, exchange_rate_cop_per_usd numeric(38,18), original_amount numeric(38,18) not null, primary key (id))",
                "CREATE TABLE fixed_expenses (id integer, currency varchar(10) not null check ((currency in ('COP','USD','EUR'))), description varchar(255) not null, original_amount numeric(38,18) not null, primary key (id))",
                "CREATE TABLE movements (id integer, amount_cop numeric(38,2) not null, currency varchar(10) not null check ((currency in ('COP','USD','EUR'))), date date, description varchar(255) not null, exchange_rate_cop_per_usd numeric(38,18), fixed_expense_id bigint, original_amount numeric(38,18) not null, period_id bigint, type varchar(20) not null check ((type in ('EXPENSE','INCOME'))), primary key (id))",
                "CREATE TABLE periods (id integer, end_date date not null, start_date date not null, primary key (id))",
                "INSERT INTO periods VALUES (1, 1796860800000, 1795737600000)",
                "INSERT INTO fixed_expenses VALUES (1, 'COP', 'Arriendo', 1450000), (3, 'USD', 'Spotify', 5.99)",
                "INSERT INTO debts VALUES (1, 1605240.67, 'USD', 'Préstamo', 4012.123456, 400.1)",
                "INSERT INTO movements (id, type, date, description, original_amount, currency,"
                        + " exchange_rate_cop_per_usd, amount_cop, period_id, fixed_expense_id) VALUES"
                        + " (1, 'INCOME', 1795737600000, 'Sueldo', 3800000, 'COP', NULL, 3800000, 1, NULL),"
                        + " (2, 'EXPENSE', NULL, 'Spotify', 5.99, 'USD', 4050.55, 24262.79, 1, 3)");
    }

    private void startApp(Consumer<ConfigurableApplicationContext> action) {
        try (ConfigurableApplicationContext context = new SpringApplicationBuilder(AdoMoneyApplication.class)
                .web(WebApplicationType.NONE)
                .run("--spring.datasource.url=" + url, "--ado.money.sync.mdns.enabled=false")) {
            action.accept(context);
        }
    }

    private List<String> columns(String table) {
        return rows("PRAGMA table_info(" + table + ")").stream()
                .map(row -> row.split("\\|")[1])
                .toList();
    }

    private List<String> prefixed(String prefix, String query) {
        return rows(query).stream().map(row -> prefix + "|" + row).toList();
    }

    private void execute(String... statements) throws SQLException {
        try (Connection connection = DriverManager.getConnection(url);
             Statement statement = connection.createStatement()) {
            for (String sql : statements) {
                statement.execute(sql);
            }
        }
    }

    private List<String> rows(String query) {
        try (Connection connection = DriverManager.getConnection(url);
             Statement statement = connection.createStatement();
             ResultSet resultSet = statement.executeQuery(query)) {
            List<String> rows = new ArrayList<>();
            while (resultSet.next()) {
                List<String> values = new ArrayList<>();
                for (int column = 1; column <= resultSet.getMetaData().getColumnCount(); column++) {
                    values.add(normalize(resultSet.getString(column)));
                }
                rows.add(String.join("|", values));
            }
            return rows;
        } catch (SQLException exception) {
            throw new IllegalStateException(exception);
        }
    }

    private String normalize(String value) {
        if (value == null) {
            return "null";
        }
        try {
            return new BigDecimal(value).stripTrailingZeros().toPlainString();
        } catch (NumberFormatException exception) {
            return value;
        }
    }
}
