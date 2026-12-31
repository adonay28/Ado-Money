package ado.adomoney.category;

import ado.adomoney.AdoMoneyApplication;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;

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

/** Arranca la app completa sobre un archivo SQLite con el esquema anterior a las categorías. */
class CategoryMigrationTest {

    private static final List<String> DEFAULT_NAMES = List.of(
            "Trabajo", "Vivienda", "Alimentación", "Transporte", "Entretenimiento", "Otros");

    private static final String MOVEMENTS = "SELECT id, type, date, description, original_amount,"
            + " typeof(original_amount), currency, exchange_rate_cop_per_usd, amount_cop, period_id,"
            + " fixed_expense_id FROM movements ORDER BY id";
    private static final String FIXED_EXPENSES =
            "SELECT id, description, original_amount, currency FROM fixed_expenses ORDER BY id";
    private static final String DEBTS = "SELECT * FROM debts ORDER BY id";
    private static final String PERIODS = "SELECT * FROM periods ORDER BY id";

    @TempDir
    Path tempDir;

    private String url;

    @BeforeEach
    void setUp() {
        url = "jdbc:sqlite:" + tempDir.resolve("previous.db");
    }

    @Test
    void keepsEveryRecordOfThePreviousVersion() throws Exception {
        createPreviousDatabase("'COP','USD','EUR'");
        assertMigrationKeepsData();
    }

    @Test
    void keepsEveryRecordWhenCurrencyCheckAlsoNeedsMigration() throws Exception {
        createPreviousDatabase("'COP','USD'");
        assertMigrationKeepsData();
        execute("INSERT INTO fixed_expenses (currency, description, original_amount, category_id)"
                + " VALUES ('EUR', 'Hosting', 10, 1)");
    }

    @Test
    void createsDefaultsOnlyOnce() throws Exception {
        startApp(context -> {
            CategoryService service = context.getBean(CategoryService.class);
            assertEquals(DEFAULT_NAMES, service.list().stream().map(CategoryResponse::name).toList());

            service.delete(service.list().getFirst().id());
            Long renamed = service.list().getFirst().id();
            service.update(renamed, new CategoryRequest("Casa", CategoryIcon.HOME));
        });

        startApp(context -> {
            CategoryService service = context.getBean(CategoryService.class);
            assertEquals(
                    List.of("Casa", "Alimentación", "Transporte", "Entretenimiento", "Otros"),
                    service.list().stream().map(CategoryResponse::name).toList());

            service.list().forEach(category -> service.delete(category.id()));
        });

        startApp(context ->
                assertEquals(List.of(), context.getBean(CategoryService.class).list()));
    }

    private void assertMigrationKeepsData() throws SQLException {
        List<String> queries = List.of(MOVEMENTS, FIXED_EXPENSES, DEBTS, PERIODS);
        List<List<String>> before = new ArrayList<>();
        for (String query : queries) {
            before.add(rows(query));
        }
        assertEquals(List.of(4, 2, 1, 1), before.stream().map(List::size).toList());

        for (int start = 0; start < 2; start++) {
            startApp(context -> { });

            for (int index = 0; index < queries.size(); index++) {
                assertEquals(before.get(index), rows(queries.get(index)));
            }
            assertEquals(List.of("0"), rows("SELECT COUNT(category_id) FROM movements"));
            assertEquals(List.of("0"), rows("SELECT COUNT(category_id) FROM fixed_expenses"));
            assertEquals(DEFAULT_NAMES, rows("SELECT name FROM categories ORDER BY id"));
            assertEquals(List.of("ok"), rows("PRAGMA integrity_check"));
        }
    }

    private void startApp(Consumer<ConfigurableApplicationContext> action) {
        try (ConfigurableApplicationContext context = new SpringApplicationBuilder(AdoMoneyApplication.class)
                .web(WebApplicationType.NONE)
                .run("--spring.datasource.url=" + url)) {
            action.accept(context);
        }
    }

    /** Esquema que generaba Hibernate en la versión anterior. */
    private void createPreviousDatabase(String currencies) throws SQLException {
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

    private List<String> rows(String query) {
        try (Connection connection = DriverManager.getConnection(url);
             Statement statement = connection.createStatement();
             ResultSet resultSet = statement.executeQuery(query)) {
            List<String> rows = new ArrayList<>();
            while (resultSet.next()) {
                List<String> values = new ArrayList<>();
                for (int column = 1; column <= resultSet.getMetaData().getColumnCount(); column++) {
                    values.add(resultSet.getString(column));
                }
                rows.add(String.join("|", values.stream().map(String::valueOf).toList()));
            }
            return rows;
        } catch (SQLException exception) {
            throw new IllegalStateException(exception);
        }
    }
}
