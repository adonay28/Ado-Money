package ado.adomoney.category;

import ado.adomoney.AdoMoneyApplication;
import ado.adomoney.fixedexpense.FixedExpenseRepository;
import ado.adomoney.movement.MovementRepository;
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
class CategoryMigrationTest {

    private static final List<String> DEFAULT_NAMES = List.of(
            "Trabajo", "Vivienda", "Alimentación", "Transporte", "Entretenimiento", "Otros");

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
    void keepsRecordsFromTheVersionBeforeSyncMigration() throws Exception {
        createLegacyDatabase("'COP','USD','EUR'");
        assertBusinessDataUnchanged();
    }

    @Test
    void keepsRecordsWhenCurrencyCheckAlsoNeedsMigration() throws Exception {
        createLegacyDatabase("'COP','USD'");
        assertBusinessDataUnchanged();
    }

    @Test
    void keepsRecordsFromAnAlreadyMigratedDatabase() throws Exception {
        createLegacyDatabase("'COP','USD','EUR'");
        migrateOnlySyncSchema();
        assertBusinessDataUnchanged();
        assertEquals(List.of("6"), rows("SELECT COUNT(*) FROM sync_change_log WHERE entity = 'category'"));
        assertTrue(Integer.parseInt(rows("SELECT COUNT(*) FROM sync_change_log").getFirst()) > 1);
    }

    @Test
    void createsDefaultsOnlyOnceAndKeepsDeterministicIds() throws Exception {
        List<String> firstIds = new ArrayList<>();
        startApp(context -> {
            CategoryService service = context.getBean(CategoryService.class);
            assertEquals(DEFAULT_NAMES, service.list().stream().map(CategoryResponse::name).toList());
            firstIds.addAll(service.list().stream().map(CategoryResponse::id).toList());

            service.delete(service.list().getFirst().id());
            String renamed = service.list().getFirst().id();
            service.update(renamed, new CategoryRequest("Casa", CategoryIcon.HOME));
        });

        startApp(context -> {
            CategoryService service = context.getBean(CategoryService.class);
            assertEquals(
                    List.of("Casa", "Alimentación", "Transporte", "Entretenimiento", "Otros"),
                    service.list().stream().map(CategoryResponse::name).toList());
            assertEquals(firstIds.get(1), service.list().getFirst().id());

            service.list().forEach(category -> service.delete(category.id()));
        });

        startApp(context ->
                assertEquals(List.of(), context.getBean(CategoryService.class).list()));

        Path other = tempDir.resolve("other.db");
        String previous = url;
        url = "jdbc:sqlite:" + other;
        startApp(context -> assertEquals(
                firstIds,
                context.getBean(CategoryService.class).list().stream().map(CategoryResponse::id).toList()));
        url = previous;
    }

    private void assertBusinessDataUnchanged() throws SQLException {
        List<String> before = businessRows();
        assertEquals(List.of(4, 2, 1, 1), List.of(
                count("movements"), count("fixed_expenses"), count("debts"), count("periods")));

        for (int start = 0; start < 2; start++) {
            startApp(context -> {
                assertEquals(4, context.getBean(MovementRepository.class).count());
                assertEquals(2, context.getBean(FixedExpenseRepository.class).count());
                assertEquals(DEFAULT_NAMES, context.getBean(CategoryService.class).list().stream()
                        .map(CategoryResponse::name)
                        .toList());
                context.getBean(MovementRepository.class).findAll().forEach(movement ->
                        assertEquals(null, movement.getCategoryId()));
            });
            assertEquals(before, businessRows());
            assertEquals(List.of("0"), rows("SELECT COUNT(category_id) FROM movements"));
            assertEquals(List.of("0"), rows("SELECT COUNT(category_id) FROM fixed_expenses"));
            assertEquals(List.of("ok"), rows("PRAGMA integrity_check"));
        }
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
        rows.addAll(prefixed("p", "SELECT start_date, end_date FROM periods ORDER BY start_date"));
        return rows;
    }

    private List<String> prefixed(String prefix, String query) {
        return rows(query).stream().map(row -> prefix + "|" + row).toList();
    }

    private void migrateOnlySyncSchema() {
        // Arranca la versión con sincronización y luego retira lo que añade categorías,
        // dejando UUID, metadatos y un changelog como el de una base ya emparejada.
        startApp(context -> { });
        try {
            execute(
                    "DROP TABLE categories",
                    "ALTER TABLE movements DROP COLUMN category_id",
                    "ALTER TABLE fixed_expenses DROP COLUMN category_id",
                    "DELETE FROM sync_settings WHERE setting_key LIKE 'categories.%'",
                    "DELETE FROM sync_change_log WHERE entity = 'category'",
                    """
                            UPDATE sync_change_log
                            SET payload = replace(payload, ',"categoryId":null', '')
                            """);
        } catch (SQLException exception) {
            throw new IllegalStateException(exception);
        }
    }

    private void startApp(Consumer<ConfigurableApplicationContext> action) {
        try (ConfigurableApplicationContext context = new SpringApplicationBuilder(AdoMoneyApplication.class)
                .web(WebApplicationType.NONE)
                .run("--spring.datasource.url=" + url, "--ado.money.sync.mdns.enabled=false")) {
            action.accept(context);
        }
    }

    private void createLegacyDatabase(String currencies) throws SQLException {
        String currency = "currency varchar(10) not null check ((currency in (" + currencies + "))), ";
        execute(
                "CREATE TABLE debts (id integer, amount_cop numeric(38,2) not null, " + currency
                        + "description varchar(255) not null, exchange_rate_cop_per_usd numeric(38,18),"
                        + " original_amount numeric(38,18) not null, primary key (id))",
                "CREATE TABLE fixed_expenses (id integer, " + currency
                        + "description varchar(255) not null, original_amount numeric(38,18) not null,"
                        + " primary key (id))",
                "CREATE TABLE movements (id integer, amount_cop numeric(38,2) not null, " + currency
                        + "date date, description varchar(255) not null,"
                        + " exchange_rate_cop_per_usd numeric(38,18), fixed_expense_id bigint,"
                        + " original_amount numeric(38,18) not null, period_id bigint,"
                        + " type varchar(20) not null check ((type in ('EXPENSE','INCOME'))), primary key (id))",
                "CREATE TABLE periods (id integer, end_date date not null, start_date date not null,"
                        + " primary key (id))",
                "INSERT INTO periods VALUES (1, 1796860800000, 1795737600000)",
                "INSERT INTO fixed_expenses VALUES (1, 'COP', 'Arriendo', 1450000), (3, 'USD', 'Spotify', 5.99)",
                "INSERT INTO debts VALUES (1, 1605240.67, 'USD', 'Préstamo', 4012.123456, 400.1)",
                "INSERT INTO movements (id, type, date, description, original_amount, currency,"
                        + " exchange_rate_cop_per_usd, amount_cop, period_id, fixed_expense_id) VALUES"
                        + " (1, 'INCOME', 1795737600000, 'Sueldo', 3800000, 'COP', NULL, 3800000, 1, NULL),"
                        + " (2, 'EXPENSE', NULL, 'Spotify', 5.99, 'USD', 4050.55, 24262.79, 1, 3),"
                        + " (5, 'EXPENSE', NULL, 'Mercado', 410250.505, 'COP', NULL, 410250.51, 1, NULL),"
                        + " (9, 'INCOME', NULL, 'Freelance', 350, 'USD', 4012.123456789, 1404243.21, NULL, NULL)");
    }

    private void execute(String... statements) throws SQLException {
        try (Connection connection = DriverManager.getConnection(url);
             Statement statement = connection.createStatement()) {
            for (String sql : statements) {
                statement.execute(sql);
            }
        }
    }

    private int count(String table) {
        return Integer.parseInt(rows("SELECT COUNT(*) FROM " + table).getFirst());
    }

    private List<String> rows(String query) {
        try (Connection connection = DriverManager.getConnection(url);
             Statement statement = connection.createStatement();
             ResultSet resultSet = statement.executeQuery(query)) {
            List<String> rows = new ArrayList<>();
            while (resultSet.next()) {
                List<String> values = new ArrayList<>();
                for (int column = 1; column <= resultSet.getMetaData().getColumnCount(); column++) {
                    String value = resultSet.getString(column);
                    values.add(normalize(value));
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
