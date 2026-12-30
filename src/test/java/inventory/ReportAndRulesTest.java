package inventory;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.sql.SQLException;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** The occupancy report, the rate history trigger and the table constraints. */
class ReportAndRulesTest extends DatabaseTest {

    @Test
    void occupancyMatchesAHandCount() throws SQLException {
        book("DELUXE", "2026-06-10", "2026-06-12");
        book("DELUXE", "2026-06-11", "2026-06-13");
        long cancelled = book("SUITE", "2026-06-10", "2026-06-12");
        value(db, "SELECT cancel_booking(?, '2026-06-01')", cancelled);

        assertEquals(List.of(
                        "2026-06-10 DELUXE 1 3 33.3",
                        "2026-06-10 SUITE 0 1 0.0",
                        "2026-06-11 DELUXE 2 3 66.7",
                        "2026-06-11 SUITE 0 1 0.0",
                        "2026-06-12 DELUXE 1 3 33.3",
                        "2026-06-12 SUITE 0 1 0.0"),
                rows(db, "SELECT * FROM occupancy_report('2026-06-10', '2026-06-12')"));
    }

    @Test
    void aRoomTypeWithNoRoomsDoesNotBreakTheReport() throws SQLException {
        run("UPDATE room_type SET rooms = 0 WHERE code = 'SUITE'");

        assertEquals("true", value(db, """
                SELECT CASE WHEN percent IS NULL THEN 'true' END
                FROM occupancy_report('2026-06-10', '2026-06-10') WHERE room_type = 'SUITE'"""));
    }

    @Test
    void aRateChangeIsRecordedOnce() throws SQLException {
        run("UPDATE room_type SET rate = 120 WHERE code = 'SUITE'");
        run("UPDATE room_type SET rate = 120, rooms = 2 WHERE code = 'SUITE'");

        assertEquals(List.of("SUITE 99.99 120.00 postgres"),
                rows(db, "SELECT room_type, old_rate, new_rate, changed_by FROM rate_history"));
    }

    @Test
    void aRateChangeDoesNotAlterExistingBookings() throws SQLException {
        book("SUITE", "2026-06-10", "2026-06-11");
        run("UPDATE room_type SET rate = 120 WHERE code = 'SUITE'");

        assertEquals("99.99", value(db, "SELECT total FROM booking"));
    }

    /** Even the owner cannot store these, whatever the application does. */
    @ParameterizedTest
    @ValueSource(strings = {
            "departure = arrival",
            "guest = '  '",
            "total = 0",
            "refund = 10",
            "cancelled_on = '2026-06-01'",
            "cancelled_on = '2026-06-01', refund = 100",
            "cancelled_on = '2026-06-01', refund = -1"})
    void theTableRefusesImpossibleValues(String change) throws SQLException {
        book("SUITE", "2026-06-10", "2026-06-11");
        assertRefused(CHECK_VIOLATION, () -> run("UPDATE booking SET " + change));
    }
}
