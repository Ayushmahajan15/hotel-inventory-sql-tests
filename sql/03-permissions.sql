-- The front desk may look at tables and call the functions, but not change any table directly.
CREATE ROLE front_desk LOGIN;
REVOKE EXECUTE ON ALL FUNCTIONS IN SCHEMA public FROM PUBLIC;
GRANT SELECT ON room_type, booking TO front_desk;
GRANT EXECUTE ON FUNCTION book_room, cancel_booking, occupancy_report TO front_desk;
