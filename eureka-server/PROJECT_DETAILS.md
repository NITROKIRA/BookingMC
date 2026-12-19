# Ticket Booking Microservices — Project Details

This document summarizes the design in `ticket-booking-microservices-chat.md` and the modules that have been built from it.

## Goal

A ticket booking system where two users can never book the same seat. The core flow is **select seats → temporarily lock them → pay → confirm**. If payment does not happen before the lock expires, the seats are released and the booking is cancelled.

Learning focus: service discovery, gateway routing, JWT security, database-per-service, Flyway migrations, Redis locking, optimistic locking, synchronous Feign calls, and a mini-Saga with compensation.

## Services

The repository is a folder of independent Maven projects (no parent aggregator). Each service has its own `pom.xml`, `application.yaml`, and Flyway migration.

| Module | Port | Database | Responsibility |
|---|---|---|---|
| `eureka-server` (root) | 8761 | — | Service registry |
| `api-gateway` | 8080 | — | Single entry point, JWT validation, routes, identity headers |
| `auth-service` | 8081 | `auth_db` | Registration, login, refresh-token rotation, logout, JWT issuance |
| `catalog-service` | 8082 | `catalog_db` | Movies, venues, screens, shows; admin-only writes |
| `seat-service` | 8083 | `seat_db` | Seat map and Redis-based locking (heart of the project) |
| `booking-service` | 8084 | `booking_db` | Booking state machine and Saga coordination |
| `payment-service` | 8085 | `payment_db` | Mock payment gateway, success/failure results |
| `notification-service` | 8086 | `notification_db` | Booking confirmation records (mock email) |
| `config-server` | 8888 | — | Native-profile config repository for shared settings |

## Shared conventions

- Java 17, Spring Boot 4.1.2, Spring Cloud 2025.1.4 (the gateway was generated with Boot 4.0.10 / Cloud 2025.1.5)
- Web: `spring-boot-starter-webmvc`; Gateway: `spring-cloud-starter-gateway-server-webflux` (no Spring MVC on the gateway classpath)
- JPA with `ddl-auto: validate` and `open-in-view: false`; schema owned by Flyway
- PostgreSQL at `localhost:5432`, user/password `postgres`/`postgres`
- Eureka at `http://localhost:8761/eureka`
- JWT library `jjwt` 0.12.6 in both Auth and Gateway; the secret must be identical in `auth-service/src/main/resources/application.yaml` and `api-gateway/src/main/resources/application.yaml`
- Package pattern: `com.ticketbooking.<service>` with `config`, `controller`, `dto`, `entity`, `repository`, `service` subpackages

## Databases

- `auth_db`: `users`, `refresh_tokens`
- `catalog_db`: `movies`, `venues`, `screens`, `shows` (FKs only inside this database)
- `seat_db`: `show_seats` (`show_id`, `seat_number`, `status`, `price`, `locked_by`, `lock_expires_at`, `version`) with a unique constraint on `(show_id, seat_number)`
- `booking_db`: `bookings`, `booking_seats`
- `payment_db`: `payments`
- `notification_db`: `notifications`

Services reference each other by ID only; there are no foreign keys across databases.

## Seat locking design

- States: `AVAILABLE → LOCKED → BOOKED`
- A Lua script executed through `StringRedisTemplate` atomically sets `seat:{showId}:{seatNumber}` with `NX EX 600` for all requested seats, rolling back keys it acquired if any one fails. This gives all-or-nothing multi-seat locking.
- PostgreSQL remains the source of truth: `@Version` provides optimistic locking and the unique constraint is the final safety net.
- `expireLocks()` is a scheduled job that finds `LOCKED` rows with `lock_expires_at < now`, marks them `AVAILABLE`, and removes their Redis keys.
- Seats for a show are generated explicitly with `POST /api/seats/shows/{showId}/generate` using row count (A..Z) and seats per row (1..50). Replacing this with an event from Catalog is future work.

## Booking flow (mini-Saga)

1. Booking calls `POST /api/seats/lock` through Feign and receives the locked seats with their prices.
2. A `PENDING` booking is saved with `totalAmount` and `expiresAt` (lock TTL).
3. Payment is charged through `POST /api/payments/charge`.
4. On success, seats are confirmed as `BOOKED`, the booking becomes `CONFIRMED`, and a notification is created (best-effort).
5. On failure or exception, seats are released, the booking becomes `CANCELLED`, and an error is returned. Cancelling a `PENDING` booking follows the same compensation path.

## API endpoints

All business endpoints are reachable through the gateway on port 8080. Paths under `/api/auth/**` and `/actuator/health` are public; every other request requires `Authorization: Bearer <token>`. The gateway strips any client-supplied `X-User-*` headers and injects `X-User-Id`, `X-User-Email`, and `X-User-Role` from the verified token.

| Service | Endpoints |
|---|---|
| Auth | `POST /api/auth/register`, `/login`, `/refresh`, `/logout` |
| Catalog | `GET /api/catalog/movies`, `/movies/{id}`, `/venues?city=`, `/shows?movieId=&city=`, `/shows/{id}`; admin writes under `/api/catalog/admin/{movies,venues,screens,shows}` (requires `X-User-Role: ADMIN`) |
| Seat | `POST /api/seats/shows/{showId}/generate`, `GET /api/seats/shows/{showId}`, `POST /api/seats/lock`, `/confirm`, `/release` |
| Booking | `POST /api/bookings`, `GET /api/bookings/{id}`, `GET /api/bookings/my`, `POST /api/bookings/{id}/cancel` (user from `X-User-Id`) |
| Payment | `POST /api/payments/charge`, `GET /api/payments/{id}`, `GET /api/payments/booking/{bookingId}` |
| Notification | `POST /api/notifications`, `GET /api/notifications/{id}`, `GET /api/notifications/user/{userId}` |

Gateway routes use `lb://<service-name>` so Eureka provides instance lookup and load balancing.

## Config server

Runs on 8888 with the `native` profile and `classpath:/config`. It serves `application.yaml` plus per-service files for auth, catalog, seat, booking, payment, notification, and gateway (ports, Eureka URL, JWT lifetimes, lock TTLs). Services do not yet depend on Config Client, so their local `application.yaml` files are still authoritative.

## Local setup

1. Start PostgreSQL and Redis, then create the six databases listed above.
2. Build each module with `mvn clean install -DskipTests` (or compile with `mvn -DskipTests compile`).
3. Start services in order: Eureka (8761) → Config Server (8888) → Auth (8081) → Catalog (8082) → Seat (8083) → Payment (8085) → Notification (8086) → Booking (8084) → Gateway (8080).
4. Verify all instances at `http://localhost:8761`.
5. Register a user, promote it in `auth_db` with `UPDATE users SET role = 'ADMIN' WHERE email = '...'`, and log in again so the JWT contains the new role.
6. Create a movie, venue, screen, and show through `/api/catalog/admin/**`, generate seats for that show, then create a booking through `/api/bookings`.

Example request files are included as `auth.http`, `catalog.http`, `seat.http`, `booking.http`, `payment.http`, and `notification.http`.

## Status and next steps

Implemented: all nine modules, gateway routes and JWT filter, Redis seat locking with expiry, Feign coordination, and Saga compensation.

Not yet implemented (phased work from the chat notes): Kafka/RabbitMQ events (`PaymentSucceeded`, `PaymentFailed`, `BookingConfirmed`, `LockExpired`), Docker Compose, Resilience4j circuit breakers and retries, Config Client wiring, Micrometer/Zipkin tracing, the 100-parallel-request concurrency test, and a frontend or Postman collection.
