package inventory;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import io.zonky.test.db.postgres.embedded.EmbeddedPostgres;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;

/** Starts one PostgreSQL server for the whole run. Every test begins with two room types and no bookings. */
abstract class DatabaseTest {

    static final String SOLD_OUT = "HB001";
    static final String BAD_INPUT = "HB002";
    static final String NOT_FOUND = "HB003";
    static final String ALREADY_CANCELLED = "HB004";
    static final String CHECK_VIOLATION = "23514";
    static final String NO_PERMISSION = "42501";

    private static final EmbeddedPostgres SERVER = startServer();

    /** The database owner. */
    Connection db;

    private static EmbeddedPostgres startServer() {
        try {
            EmbeddedPostgres server = EmbeddedPostgres.start();
            try (Connection owner = server.getPostgresDatabase().getConnection();
                 Statement statement = owner.createStatement()) {
                for (String file : List.of("01-schema.sql", "02-functions.sql", "03-permissions.sql")) {
                    statement.execute(Files.readString(Path.of("sql", file)));
                }
            }
            return server;
        } catch (Exception e) {
            throw new IllegalStateException("Could not prepare the database", e);
        }
    }

    static Connection connectAs(String user) throws SQLException {
        return SERVER.getDatabase(user, "postgres").getConnection();
    }

    @BeforeEach
    void resetData() throws SQLException {
        db = connectAs("postgres");
        run("TRUNCATE booking, rate_history, room_type RESTART IDENTITY");
        run("INSERT INTO room_type VALUES ('DELUXE', 3, 4500.50), ('SUITE', 1, 99.99)");
        run("TRUNCATE rate_history");
    }

    @AfterEach
    void disconnect() throws SQLException {
        db.close();
    }

    static long book(Connection connection, String roomType, String arrival, String departure) throws SQLException {
        return Long.parseLong(value(connection, "SELECT book_room(?, 'Asha', ?::date, ?::date)",
                roomType, arrival, departure));
    }

    long book(String roomType, String arrival, String departure) throws SQLException {
        return book(db, roomType, arrival, departure);
    }

    void run(String sql) throws SQLException {
        try (Statement statement = db.createStatement()) {
            statement.execute(sql);
        }
    }

    /** First column of the only row, as text. */
    static String value(Connection connection, String sql, Object... parameters) throws SQLException {
        List<String> rows = rows(connection, sql, parameters);
        assertEquals(1, rows.size(), "rows returned");
        return rows.get(0);
    }

    /** Every row as text, with its columns separated by one space. */
    static List<String> rows(Connection connection, String sql, Object... parameters) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            for (int i = 0; i < parameters.length; i++) {
                statement.setObject(i + 1, parameters[i]);
            }
            List<String> rows = new ArrayList<>();
            ResultSet result = statement.executeQuery();
            while (result.next()) {
                List<String> columns = new ArrayList<>();
                for (int c = 1; c <= result.getMetaData().getColumnCount(); c++) {
                    columns.add(result.getString(c));
                }
                rows.add(String.join(" ", columns));
            }
            return rows;
        }
    }

    interface SqlAction {
        void run() throws SQLException;
    }

    static void assertRefused(String errorCode, SqlAction action) {
        assertEquals(errorCode, assertThrows(SQLException.class, action::run).getSQLState());
    }

}
