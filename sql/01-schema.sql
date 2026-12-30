CREATE TABLE room_type (
    code  text          PRIMARY KEY,
    rooms int           NOT NULL CHECK (rooms >= 0),
    rate  numeric(10,2) NOT NULL CHECK (rate > 0)
);

CREATE TABLE booking (
    id           bigint        GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    room_type    text          NOT NULL REFERENCES room_type,
    guest        text          NOT NULL CHECK (guest ~ '\S'),
    arrival      date          NOT NULL,
    departure    date          NOT NULL,
    total        numeric(12,2) NOT NULL CHECK (total > 0),
    cancelled_on date,
    refund       numeric(12,2),
    CHECK (departure > arrival),
    CHECK ((cancelled_on IS NULL) = (refund IS NULL)),
    CHECK (refund BETWEEN 0 AND total)
);

CREATE INDEX booking_active_dates ON booking (room_type, arrival, departure) WHERE cancelled_on IS NULL;

-- Filled by a trigger whenever a rate changes.
CREATE TABLE rate_history (
    room_type  text          NOT NULL,
    old_rate   numeric(10,2) NOT NULL,
    new_rate   numeric(10,2) NOT NULL,
    changed_by text          NOT NULL,
    changed_at timestamptz   NOT NULL DEFAULT now()
);
