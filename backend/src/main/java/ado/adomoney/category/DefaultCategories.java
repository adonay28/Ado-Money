package ado.adomoney.category;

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
import java.util.List;

/**
 * Crea la lista inicial de categorías una sola vez por base de datos. La marca queda en
 * {@code PRAGMA user_version}, que viaja dentro del archivo y de sus respaldos: así no
 * reaparecen las categorías eliminadas, ni siquiera cuando se borran todas.
 */
@Component
public class DefaultCategories implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DefaultCategories.class);

    private static final int SEEDED_VERSION = 1;

    private static final List<Category> DEFAULTS = List.of(
            new Category("Trabajo", CategoryIcon.WORK),
            new Category("Vivienda", CategoryIcon.HOME),
            new Category("Alimentación", CategoryIcon.FOOD),
            new Category("Transporte", CategoryIcon.TRANSPORT),
            new Category("Entretenimiento", CategoryIcon.ENTERTAINMENT),
            new Category("Otros", CategoryIcon.OTHER));

    private final DataSource dataSource;

    public DefaultCategories(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    @Override
    public void run(ApplicationArguments args) throws SQLException {
        try (Connection connection = dataSource.getConnection()) {
            if (userVersion(connection) >= SEEDED_VERSION) {
                return;
            }

            boolean autoCommit = connection.getAutoCommit();
            connection.setAutoCommit(false);
            try {
                insertDefaults(connection);
                try (Statement statement = connection.createStatement()) {
                    statement.execute("PRAGMA user_version = " + SEEDED_VERSION);
                }
                connection.commit();
            } catch (SQLException exception) {
                connection.rollback();
                throw exception;
            } finally {
                connection.setAutoCommit(autoCommit);
            }
        }
        log.info("Lista inicial de categorías creada");
    }

    private int userVersion(Connection connection) throws SQLException {
        try (Statement statement = connection.createStatement();
             ResultSet resultSet = statement.executeQuery("PRAGMA user_version")) {
            return resultSet.getInt(1);
        }
    }

    private void insertDefaults(Connection connection) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "INSERT INTO categories (name, icon) VALUES (?, ?)")) {
            for (Category category : DEFAULTS) {
                statement.setString(1, category.getName());
                statement.setString(2, category.getIcon().name());
                statement.executeUpdate();
            }
        }
    }
}
