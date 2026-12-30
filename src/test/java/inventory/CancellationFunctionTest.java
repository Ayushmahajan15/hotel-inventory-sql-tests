package inventory;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.sql.SQLException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class CancellationFunctionTest extends DatabaseTest {

    /** One night in the suite costs 99.99, so half of it has to be rounded. */
    @ParameterizedTest(name = "cancelled on {0}: refund {1}")
    @CsvSource({
            "2026-06-01, 99.99",
            "2026-06-13, 99.99",
            "2026-06-14, 50.00",
            "2026-06-19, 50.00",
            "2026-06-20, 0.00",
            "2026-06-21, 0.00"})
    void refundDependsOnTheNotice(String today, String refund) throws SQLException {
        long id = book("SUITE", "2026-06-20", "2026-06-21");

        assertEquals(refund, value(db, "SELECT cancel_booking(?, ?::date)", id, today));
        assertEquals(today + " " + refund, value(db, "SELECT cancelled_on || ' ' || refund FROM booking"));
    }

    @Test
    void aCancelledRoomCanBeSoldAgain() throws SQLException {
        cancel(book("SUITE", "2026-06-20", "2026-06-21"));
        book("SUITE", "2026-06-20", "2026-06-21");
    }

    @Test
    void cancellingTwiceDoesNotRefundTwice() throws SQLException {
        long id = book("SUITE", "2026-06-20", "2026-06-21");
        cancel(id);

        assertRefused(ALREADY_CANCELLED, () -> value(db, "SELECT cancel_booking(?, '2026-06-20')", id));
        assertEquals("99.99", value(db, "SELECT refund FROM booking"));
    }

    @Test
    void refusesAnUnknownBookingOrAMissingDate() throws SQLException {
        long id = book("SUITE", "2026-06-20", "2026-06-21");

        assertRefused(NOT_FOUND, () -> cancel(id + 1));
        assertRefused(BAD_INPUT, () -> value(db, "SELECT cancel_booking(?, NULL)", id));
    }

    private void cancel(long id) throws SQLException {
        value(db, "SELECT cancel_booking(?, '2026-06-01')", id);
    }
}
