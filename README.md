# Hotel Inventory SQL Tests

[![tests](https://github.com/Ayushmahajan15/hotel-inventory-sql-tests/actions/workflows/tests.yml/badge.svg)](https://github.com/Ayushmahajan15/hotel-inventory-sql-tests/actions/workflows/tests.yml)

Hotel room inventory where the rules live **in the database**: PL/pgSQL functions, a trigger, constraints and
permissions. JUnit tests check them on a real PostgreSQL server.

**Stack:** PostgreSQL 18, PL/pgSQL, SQL, Java 17, JDBC, JUnit 5, Maven

## Run it

Needs JDK 17 or newer. The tests download PostgreSQL and start it by themselves, so there is nothing to install.

```
./mvnw test     # 59 tests
```

On Windows use `mvnw.cmd`. PostgreSQL refuses to start from an administrator or root account.

## What is in the database

| File | Contents |
|---|---|
| [01-schema.sql](sql/01-schema.sql) | Tables, constraints and an index |
| [02-functions.sql](sql/02-functions.sql) | `book_room`, `cancel_booking`, `occupancy_report`, rate history trigger |
| [03-permissions.sql](sql/03-permissions.sql) | A `front_desk` login that can only change data through the functions |

## What is tested

- **Availability**: counted night by night, so back-to-back stays do not block a free room.
- **Refunds**: both sides of the 7-day and 1-day limits, and rounding.
- **Permissions**: connecting as `front_desk`, direct changes to the tables are refused.
- **Simultaneous use**: ten connections compete for three rooms, and ten cancel the same booking.

### Do the tests notice real mistakes?

I broke a copy of the SQL in three ways:

| Change | Result |
|---|---|
| Remove the row lock from `book_room` | All 5 rounds failed: 7 to 10 guests booked into 3 rooms |
| Remove the row lock from `cancel_booking` | 4 of 5 rounds failed: the same booking refunded 2 to 4 times |
| Let `front_desk` write to the tables | 4 permission tests failed |

Full list of cases: [docs/TEST_CASES.md](docs/TEST_CASES.md)

## Limits

The caller passes in the cancellation date, so the database trusts the application to send the right day. PL/pgSQL is
similar to Oracle's PL/SQL but not identical, and these scripts run only on PostgreSQL.
