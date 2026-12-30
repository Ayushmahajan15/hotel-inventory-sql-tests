-- Error codes the application can rely on:
--   HB001 sold out   HB002 bad input   HB003 not found   HB004 already cancelled

-- Most rooms of one type in use on any single night of the stay.
CREATE FUNCTION peak_rooms_sold(p_room_type text, p_arrival date, p_departure date) RETURNS int
LANGUAGE sql STABLE AS $$
    SELECT coalesce(max(sold), 0)::int
    FROM (
        SELECT count(*) AS sold
        FROM generate_series(p_arrival, p_departure - 1, interval '1 day') AS night
        JOIN booking b ON b.room_type = p_room_type
                      AND b.cancelled_on IS NULL
                      AND b.arrival <= night AND b.departure > night
        GROUP BY night
    ) AS per_night
$$;

CREATE FUNCTION book_room(p_room_type text, p_guest text, p_arrival date, p_departure date) RETURNS bigint
LANGUAGE plpgsql SECURITY DEFINER SET search_path = public, pg_temp AS $$
DECLARE
    v_type room_type;
    v_id   bigint;
BEGIN
    IF p_guest IS NULL OR p_guest !~ '\S' THEN
        RAISE EXCEPTION 'Guest name is required' USING ERRCODE = 'HB002';
    END IF;
    IF p_arrival IS NULL OR p_departure IS NULL OR p_departure - p_arrival NOT BETWEEN 1 AND 30 THEN
        RAISE EXCEPTION 'Stay must be 1 to 30 nights' USING ERRCODE = 'HB002';
    END IF;

    -- The lock makes bookings for the same room type wait for each other, so two cannot both take the last room.
    SELECT * INTO v_type FROM room_type WHERE code = p_room_type FOR UPDATE;
    IF NOT FOUND THEN
        RAISE EXCEPTION 'No such room type' USING ERRCODE = 'HB003';
    END IF;

    IF peak_rooms_sold(p_room_type, p_arrival, p_departure) >= v_type.rooms THEN
        RAISE EXCEPTION 'Sold out' USING ERRCODE = 'HB001';
    END IF;

    INSERT INTO booking (room_type, guest, arrival, departure, total)
    VALUES (p_room_type, p_guest, p_arrival, p_departure, v_type.rate * (p_departure - p_arrival))
    RETURNING id INTO v_id;
    RETURN v_id;
END $$;

-- Refund: 7 or more days before arrival 100%, 1 to 6 days 50%, later nothing.
CREATE FUNCTION cancel_booking(p_id bigint, p_today date) RETURNS numeric
LANGUAGE plpgsql SECURITY DEFINER SET search_path = public, pg_temp AS $$
DECLARE
    v_booking booking;
    v_refund  numeric(12,2);
BEGIN
    IF p_today IS NULL THEN
        RAISE EXCEPTION 'Date is required' USING ERRCODE = 'HB002';
    END IF;
    SELECT * INTO v_booking FROM booking WHERE id = p_id FOR UPDATE;
    IF NOT FOUND THEN
        RAISE EXCEPTION 'No such booking' USING ERRCODE = 'HB003';
    END IF;
    IF v_booking.cancelled_on IS NOT NULL THEN
        RAISE EXCEPTION 'Already cancelled' USING ERRCODE = 'HB004';
    END IF;

    v_refund := v_booking.total * CASE
        WHEN v_booking.arrival - p_today >= 7 THEN 1
        WHEN v_booking.arrival - p_today >= 1 THEN 0.5
        ELSE 0
    END;
    UPDATE booking SET cancelled_on = p_today, refund = v_refund WHERE id = p_id;
    RETURN v_refund;
END $$;

-- One row per night and room type, including nights with nothing sold. Both dates are included.
CREATE FUNCTION occupancy_report(p_from date, p_to date)
RETURNS TABLE (night date, room_type text, sold int, rooms int, percent numeric)
LANGUAGE sql STABLE SECURITY DEFINER SET search_path = public, pg_temp AS $$
    SELECT n::date, t.code, count(b.id)::int, t.rooms, round(100.0 * count(b.id) / nullif(t.rooms, 0), 1)
    FROM generate_series(p_from, p_to, interval '1 day') AS n
    CROSS JOIN room_type t
    LEFT JOIN booking b ON b.room_type = t.code
                       AND b.cancelled_on IS NULL
                       AND b.arrival <= n AND b.departure > n
    GROUP BY n, t.code, t.rooms
    ORDER BY n, t.code
$$;

CREATE FUNCTION record_rate_change() RETURNS trigger
LANGUAGE plpgsql SECURITY DEFINER SET search_path = public, pg_temp AS $$
BEGIN
    INSERT INTO rate_history (room_type, old_rate, new_rate, changed_by)
    VALUES (NEW.code, OLD.rate, NEW.rate, session_user);
    RETURN NEW;
END $$;

CREATE TRIGGER rate_changed AFTER UPDATE ON room_type
FOR EACH ROW WHEN (OLD.rate IS DISTINCT FROM NEW.rate) EXECUTE FUNCTION record_rate_change();
