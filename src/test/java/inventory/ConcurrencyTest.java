package inventory;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Timeout;

/** Ten connections act at the same moment. */
@Timeout(value = 60, threadMode = Timeout.ThreadMode.SEPARATE_THREAD)
class ConcurrencyTest extends DatabaseTest {

    private static final int CONNECTIONS = 10;

    @RepeatedTest(5)
    void tenGuestsForThreeRoomsGiveExactlyThreeBookings() throws Exception {
        List<String> results = atTheSameTime(connection -> book(connection, "DELUXE", "2026-06-10", "2026-06-12"));

        assertEquals(3, Collections.frequency(results, "ok"), results.toString());
        assertEquals(7, Collections.frequency(results, SOLD_OUT), results.toString());
        assertEquals("3", value(db, "SELECT count(*) FROM booking"));
    }

    @RepeatedTest(5)
    void tenCancellationsOfOneBookingGiveOneRefund() throws Exception {
        long id = book("SUITE", "2026-06-10", "2026-06-11");

        List<String> results = atTheSameTime(connection ->
                value(connection, "SELECT cancel_booking(?, '2026-06-01')", id));

        assertEquals(1, Collections.frequency(results, "ok"), results.toString());
        assertEquals(9, Collections.frequency(results, ALREADY_CANCELLED), results.toString());
    }

    private interface Action {
        void run(Connection connection) throws SQLException;
    }

    /** Returns "ok" or the SQL error code for each connection. */
    private static List<String> atTheSameTime(Action action) throws Exception {
        CyclicBarrier start = new CyclicBarrier(CONNECTIONS);
        Callable<String> worker = () -> {
            try (Connection connection = connectAs("front_desk")) {
                start.await(20, TimeUnit.SECONDS);
                action.run(connection);
                return "ok";
            } catch (SQLException e) {
                return e.getSQLState();
            }
        };
        ExecutorService pool = Executors.newFixedThreadPool(CONNECTIONS);
        try {
            List<String> results = new ArrayList<>();
            for (Future<String> result : pool.invokeAll(Collections.nCopies(CONNECTIONS, worker))) {
                results.add(result.get());
            }
            return results;
        } finally {
            pool.shutdownNow();
        }
    }
}
