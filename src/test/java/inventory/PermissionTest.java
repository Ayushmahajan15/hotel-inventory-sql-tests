package inventory;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.sql.Connection;
import java.sql.SQLException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** Connects as front_desk, the login the application would use. */
class PermissionTest extends DatabaseTest {

    private Connection frontDesk;

    @BeforeEach
    void connect() throws SQLException {
        frontDesk = connectAs("front_desk");
    }

    @AfterEach
    void close() throws SQLException {
        frontDesk.close();
    }

    @Test
    void canBookCancelAndReadTheReport() throws SQLException {
        long id = book(frontDesk, "SUITE", "2026-06-10", "2026-06-11");
        assertEquals("100.0", value(frontDesk, """
                SELECT percent FROM occupancy_report('2026-06-10', '2026-06-10') WHERE room_type = 'SUITE'"""));
        assertEquals("99.99", value(frontDesk, "SELECT cancel_booking(?, '2026-06-01')", id));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "INSERT INTO booking (room_type, guest, arrival, departure, total) "
                    + "VALUES ('SUITE', 'Asha', '2026-06-10', '2026-06-11', 0.01)",
            "UPDATE booking SET total = 0.01",
            "DELETE FROM booking",
            "UPDATE room_type SET rate = 1",
            "SELECT * FROM rate_history",
            "SELECT peak_rooms_sold('SUITE', '2026-06-10', '2026-06-11')"})
    void cannotGoAroundTheFunctions(String sql) {
        assertRefused(NO_PERMISSION, () -> {
            try (var statement = frontDesk.createStatement()) {
                statement.execute(sql);
            }
        });
    }
}
