CREATE TABLE show_seats (
    id              BIGSERIAL PRIMARY KEY,
    show_id         BIGINT        NOT NULL,
    seat_number     VARCHAR(10)   NOT NULL,
    status          VARCHAR(20)   NOT NULL,
    price           NUMERIC(10,2) NOT NULL,
    locked_by       VARCHAR(50),
    lock_expires_at TIMESTAMP,
    version         BIGINT        NOT NULL DEFAULT 0,
    CONSTRAINT uk_show_seats_show_seat UNIQUE (show_id, seat_number)
);

CREATE INDEX idx_show_seats_show ON show_seats (show_id);
