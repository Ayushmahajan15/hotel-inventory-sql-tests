package inventory;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.sql.SQLException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class BookingFunctionTest extends DatabaseTest {

    @Test
    void storesTheBookingWithTheRightTotal() throws SQLException {
        long id = book("DELUXE", "2026-06-10", "2026-06-13");

        assertEquals("DELUXE Asha 2026-06-10 2026-06-13 13501.50",
                value(db, "SELECT concat_ws(' ', room_type, guest, arrival, departure, total) FROM booking WHERE id = ?",
                        id));
    }

    @ParameterizedTest(name = "{0} to {1}: {2}")
    @CsvSource(nullValues = "null", value = {
            "2026-06-10, 2026-06-10, HB002",
            "2026-06-10, 2026-06-09, HB002",
            "2026-06-10, 2026-07-11, HB002",
            "null,       2026-06-10, HB002",
            "2026-06-10, null,       HB002"})
    void refusesABadStay(String arrival, String departure, String errorCode) throws SQLException {
        assertRefused(errorCode, () -> book("DELUXE", arrival, departure));
        assertEquals("0", value(db, "SELECT count(*) FROM booking"));
    }

    @ParameterizedTest(name = "until {0}")
    @CsvSource({"2026-06-11", "2026-07-10"})
    void acceptsTheShortestAndLongestStay(String departure) throws SQLException {
        book("DELUXE", "2026-06-10", departure);
        assertEquals("1", value(db, "SELECT count(*) FROM booking"));
    }

    @ParameterizedTest(name = "guest \"{0}\"")
    @CsvSource(nullValues = "null", value = {"null", "''", "'   '"})
    void refusesAMissingGuestName(String guest) {
        assertRefused(BAD_INPUT, () -> value(db,
                "SELECT book_room('SUITE', ?, '2026-06-10', '2026-06-11')", guest));
    }

    @Test
    void refusesAnUnknownRoomType() {
        assertRefused(NOT_FOUND, () -> book("TENT", "2026-06-10", "2026-06-11"));
    }

    /** The only suite is taken from the 10th to the 13th. */
    @ParameterizedTest(name = "{0} to {1}: free = {2}")
    @CsvSource({
            "2026-06-08, 2026-06-10, true",
            "2026-06-08, 2026-06-11, false",
            "2026-06-10, 2026-06-13, false",
            "2026-06-11, 2026-06-12, false",
            "2026-06-09, 2026-06-14, false",
            "2026-06-12, 2026-06-15, false",
            "2026-06-13, 2026-06-15, true"})
    void sellsTheSuiteOnlyWhenItIsFreeEveryNight(String arrival, String departure, boolean free) throws SQLException {
        book("SUITE", "2026-06-10", "2026-06-13");

        if (free) {
            book("SUITE", arrival, departure);
        } else {
            assertRefused(SOLD_OUT, () -> book("SUITE", arrival, departure));
        }
    }

    /** Three stays overlap the new one, but never more than two on the same night, so a third room is free. */
    @Test
    void countsRoomsPerNightNotPerStay() throws SQLException {
        book("DELUXE", "2026-06-10", "2026-06-12");
        book("DELUXE", "2026-06-12", "2026-06-14");
        book("DELUXE", "2026-06-10", "2026-06-14");

        book("DELUXE", "2026-06-10", "2026-06-14");

        assertRefused(SOLD_OUT, () -> book("DELUXE", "2026-06-10", "2026-06-14"));
    }

    @Test
    void sellingOutOneRoomTypeLeavesTheOtherAlone() throws SQLException {
        book("SUITE", "2026-06-10", "2026-06-11");
        book("DELUXE", "2026-06-10", "2026-06-11");
    }

    @Test
    void sqlInTheGuestNameIsStoredAsText() throws SQLException {
        String guest = "x'); DROP TABLE booking; --";
        value(db, "SELECT book_room('SUITE', ?, '2026-06-10', '2026-06-11')", guest);
        assertEquals(guest, value(db, "SELECT guest FROM booking"));
    }
}
