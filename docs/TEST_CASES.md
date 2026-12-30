# Test cases

Setup for every case: 3 DELUXE rooms at 4500.50, 1 SUITE at 99.99, no bookings.

| ID | Case | Expected |
|---|---|---|
| TC-01 | Book DELUXE for 3 nights | Stored with total 13501.50 |
| TC-02 | Stays of 0, -1 and 31 nights; a missing date | HB002, nothing stored |
| TC-03 | Stays of 1 and 30 nights | Accepted |
| TC-04 | Guest name missing, empty or only spaces | HB002 |
| TC-05 | Unknown room type | HB003 |
| TC-06 | Seven positions relative to a booked suite | HB001 on overlap, accepted when only touching |
| TC-07 | Three overlapping stays, never more than two on one night | A third room is still sold, then HB001 |
| TC-08 | Suite sold out, book DELUXE | Accepted |
| TC-09 | SQL in the guest name | Stored as text |
| TC-10 | Cancel 19, 7, 6, 1, 0 and -1 days before arrival | 100%, 100%, 50%, 50%, 0, 0 |
| TC-11 | Rebook a cancelled room | Accepted |
| TC-12 | Cancel twice | HB004, refund unchanged |
| TC-13 | Cancel an unknown booking; no date | HB003; HB002 |
| TC-14 | Occupancy report over 3 nights | Same as a hand count; empty nights included |
| TC-15 | Report for a type with 0 rooms | No division by zero |
| TC-16 | Change a rate, then set the same rate again | One history row |
| TC-17 | Change a rate after booking | Booking total unchanged |
| TC-18 | Seven impossible values written directly | Refused by constraints |
| TC-19 | `front_desk` books, cancels, reads the report | Allowed |
| TC-20 | `front_desk` writes to tables or reads rate history | Refused (42501) |
| TC-21 | 10 connections want 3 rooms (5 rounds) | 3 booked, 7 sold out |
| TC-22 | 10 connections cancel one booking (5 rounds) | 1 refund, 9 refused |
