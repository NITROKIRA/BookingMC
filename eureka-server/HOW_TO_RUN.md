# How to Run the Ticket Booking Microservices Project

All commands below are run from the `eureka-server` folder unless stated otherwise. The folder contains nine independent Maven projects; there is no parent aggregator, so each module is built and started separately.

## 1. Prerequisites

- JDK 17 or newer (the environment used here has JDK 26 and Maven 3.9.16)
- Maven 3.9+
- PostgreSQL on `localhost:5432`
- Redis on `localhost:6379` (required by `seat-service` for locking)
- Optional: IntelliJ IDEA HTTP Client for the included `*.http` files, or `curl.exe`

## 2. Create the databases

Connect to PostgreSQL as a superuser and create one database per service:

```sql
CREATE DATABASE auth_db;
CREATE DATABASE catalog_db;
CREATE DATABASE seat_db;
CREATE DATABASE booking_db;
CREATE DATABASE payment_db;
CREATE DATABASE notification_db;
```

Flyway creates all tables on first startup. Do not create tables manually; `ddl-auto: validate` will fail if the schema does not match the migrations.

### Credentials

- `auth-service` reads `auth-service/.env` (`DB_URL`, `DB_USERNAME`, `DB_PASSWORD`).
- All other services use inline `postgres` / `postgres` in their `src/main/resources/application.yaml`.

If your local PostgreSQL password is not `postgres`, update the `spring.datasource.password` value in `catalog-service`, `seat-service`, `booking-service`, `payment-service`, and `notification-service` to match. The checked-in `auth-service/.env` currently uses `DB_PASSWORD=0000`.

## 3. Build every module

```powershell
$modules = @(
  "eureka-server", "config-server", "auth-service", "api-gateway",
  "catalog-service", "seat-service", "booking-service",
  "payment-service", "notification-service"
)
foreach ($m in $modules) {
  if ($m -eq "eureka-server") { mvn -q -DskipTests clean install }
  else { mvn -q -DskipTests clean install -f "$m\pom.xml" }
}
```

`mvn -DskipTests compile` is enough if you only want to check that the code builds. `PROJECT_DETAILS.md` lists all modules and what they do.

## 4. Start the services

Start each in a separate terminal (or use the IntelliJ Services tool window). Order matters because services register with Eureka and call each other by name.

| Order | Module | Command | Port |
|---|---|---|---|
| 1 | Eureka Server | `mvn spring-boot:run` | 8761 |
| 2 | Config Server | `mvn spring-boot:run -f config-server\pom.xml` | 8888 |
| 3 | Auth Service | `mvn spring-boot:run -f auth-service\pom.xml` | 8081 |
| 4 | Catalog Service | `mvn spring-boot:run -f catalog-service\pom.xml` | 8082 |
| 5 | Seat Service | `mvn spring-boot:run -f seat-service\pom.xml` | 8083 |
| 6 | Payment Service | `mvn spring-boot:run -f payment-service\pom.xml` | 8085 |
| 7 | Notification Service | `mvn spring-boot:run -f notification-service\pom.xml` | 8086 |
| 8 | Booking Service | `mvn spring-boot:run -f booking-service\pom.xml` | 8084 |
| 9 | API Gateway | `mvn spring-boot:run -f api-gateway\pom.xml` | 8080 |

Alternatively run each `Application` main class from IntelliJ, or `java -jar target\<module>.jar` after packaging.

Verify discovery at **http://localhost:8761** — all eight clients should appear. Eureka registration can take up to about 30 seconds.

## 5. First-time data setup

Everything below goes through the gateway on port **8080** so the JWT filter is exercised.

### Register and log in

```bash
curl.exe -X POST http://localhost:8080/api/auth/register -H "Content-Type: application/json" -d "{""name"":""Rakesh"",""email"":""rakesh@test.com"",""password"":""password123""}"
curl.exe -X POST http://localhost:8080/api/auth/login -H "Content-Type: application/json" -d "{""email"":""rakesh@test.com"",""password"":""password123""}"
```

Copy the `accessToken` from the login response.

### Make the account an admin

Registration always creates `USER`. Promote the account directly in `auth_db`, then log in again so the role is baked into a fresh JWT:

```sql
UPDATE users SET role = 'ADMIN' WHERE email = 'rakesh@test.com';
```

### Create catalog data

Use the new admin token as `Bearer <token>`:

```bash
curl.exe -X POST http://localhost:8080/api/catalog/admin/movies -H "Authorization: Bearer ADMIN_TOKEN" -H "Content-Type: application/json" -d "{""title"":""Test Movie"",""language"":""Kannada"",""genre"":""Drama"",""durationMinutes"":140,""releaseDate"":""2026-12-01""}"
curl.exe -X POST http://localhost:8080/api/catalog/admin/venues -H "Authorization: Bearer ADMIN_TOKEN" -H "Content-Type: application/json" -d "{""name"":""PVR Orion"",""city"":""Bengaluru"",""address"":""Rajajinagar""}"
curl.exe -X POST http://localhost:8080/api/catalog/admin/screens -H "Authorization: Bearer ADMIN_TOKEN" -H "Content-Type: application/json" -d "{""venueId"":1,""name"":""Screen 1"",""rowCount"":10,""seatsPerRow"":12}"
curl.exe -X POST http://localhost:8080/api/catalog/admin/shows -H "Authorization: Bearer ADMIN_TOKEN" -H "Content-Type: application/json" -d "{""movieId"":1,""screenId"":1,""startTime"":""2026-12-20T18:30:00"",""price"":250.00}"
```

Use a future `startTime`; `@Future` rejects past dates.

### Generate seats, then book

Seats are generated explicitly for a show before booking:

```bash
curl.exe -X POST http://localhost:8080/api/seats/shows/1/generate -H "Authorization: Bearer ADMIN_TOKEN" -H "Content-Type: application/json" -d "{""rowCount"":10,""seatsPerRow"":12,""price"":250.00}"
curl.exe http://localhost:8080/api/seats/shows/1 -H "Authorization: Bearer ADMIN_TOKEN"
curl.exe -X POST http://localhost:8080/api/bookings -H "Authorization: Bearer ADMIN_TOKEN" -H "Content-Type: application/json" -d "{""showId"":1,""seatNumbers"":[""A1"",""A2""]}"
```

The gateway reads the JWT, injects `X-User-Id`, and `booking-service` uses it. Check the result with `GET /api/bookings/my` and confirm seats now show `BOOKED`.

## 6. Testing without the gateway

Each service is still reachable on its own port for local development. Send the identity header yourself:

```
POST http://localhost:8084/api/bookings
Content-Type: application/json
X-User-Id: 1

{ "showId": 1, "seatNumbers": ["A1", "A2"] }
```

The included `auth.http`, `catalog.http`, `seat.http`, `booking.http`, `payment.http`, and `notification.http` files contain ready-to-run examples. Through the gateway the token is required; directly on a service port it is not.

## 7. Common problems

| Symptom | Fix |
|---|---|
| `503 Unable to find instance for ...` | Wait for Eureka registration, or check the service name in `RouteConfig` / Feign client |
| `401` on a protected route | Missing or expired token; log in again. Also check the JWT secret matches between Auth and Gateway |
| `403` on `/api/catalog/admin/**` | Promote the user in `auth_db` and log in again |
| `Connection refused` from `seat-service` | Start Redis, or check `spring.data.redis` in its `application.yaml` |
| `Schema-validation: missing column` | Entity and migration disagree; check `@Column(name = ...)` |
| `FlywayException: Unsupported Database` | Ensure `flyway-database-postgresql` is on the classpath |
| `Port already in use` | Stop the process on that port or change `server.port` |
| `400` on creating a show | `startTime` must be in the future and in ISO format such as `2026-12-20T18:30:00` |
| `409` on creating a show or locking seats | A show already starts at that time, or the seat is already locked/booked |

## 8. Stopping and resetting

Stop services in reverse order (Gateway, Booking, Notification, Payment, Seat, Catalog, Auth, Config Server, Eureka). To reset the data, drop and recreate the six databases; Flyway will rebuild the schema on the next start. Redis keys expire automatically after 600 seconds.
