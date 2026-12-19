CREATE TABLE movies (
    id               BIGSERIAL PRIMARY KEY,
    title            VARCHAR(200) NOT NULL,
    description      VARCHAR(1000),
    language         VARCHAR(50)  NOT NULL,
    genre            VARCHAR(50)  NOT NULL,
    duration_minutes INT          NOT NULL,
    release_date     DATE
);

CREATE TABLE venues (
    id      BIGSERIAL PRIMARY KEY,
    name    VARCHAR(150) NOT NULL,
    city    VARCHAR(100) NOT NULL,
    address VARCHAR(255) NOT NULL
);

CREATE TABLE screens (
    id            BIGSERIAL PRIMARY KEY,
    venue_id      BIGINT       NOT NULL REFERENCES venues(id),
    name          VARCHAR(50)  NOT NULL,
    row_count     INT          NOT NULL,
    seats_per_row INT          NOT NULL
);

CREATE TABLE shows (
    id         BIGSERIAL PRIMARY KEY,
    movie_id   BIGINT         NOT NULL REFERENCES movies(id),
    screen_id  BIGINT         NOT NULL REFERENCES screens(id),
    start_time TIMESTAMP      NOT NULL,
    price      NUMERIC(10, 2) NOT NULL,
    UNIQUE (screen_id, start_time)
);

CREATE INDEX idx_shows_movie_start ON shows (movie_id, start_time);
