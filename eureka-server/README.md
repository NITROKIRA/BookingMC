# Ticket Booking Microservices

Creation sequence of the modules and their main files.

## 1. Eureka Server (service discovery)

- `pom.xml`
- `src/main/java/com/ticketbooking/eurekaserver/EurekaServerApplication.java`
- `src/main/resources/application.yaml`
- `src/test/java/com/ticketbooking/eurekaserver/EurekaServerApplicationTests.java`

Runs on port `8761` and is the service registry for the other modules.

## 2. Auth Service

- `auth-service/pom.xml`
- `auth-service/src/main/java/com/ticketbooking/authservice/AuthServiceApplication.java`
- `auth-service/src/main/resources/application.yaml`
- `auth-service/src/main/resources/db/migration/V1__init.sql`
- `auth-service/src/main/java/com/ticketbooking/authservice/entity/Role.java`
- `auth-service/src/main/java/com/ticketbooking/authservice/entity/User.java`
- `auth-service/src/main/java/com/ticketbooking/authservice/entity/RefreshToken.java`
- `auth-service/src/main/java/com/ticketbooking/authservice/repository/UserRepository.java`
- `auth-service/src/main/java/com/ticketbooking/authservice/repository/RefreshTokenRepository.java`
- `auth-service/src/main/java/com/ticketbooking/authservice/dto/RegisterRequest.java`
- `auth-service/src/main/java/com/ticketbooking/authservice/dto/LoginRequest.java`
- `auth-service/src/main/java/com/ticketbooking/authservice/dto/RefreshRequest.java`
- `auth-service/src/main/java/com/ticketbooking/authservice/dto/AuthResponse.java`
- `auth-service/src/main/java/com/ticketbooking/authservice/security/JwtService.java`
- `auth-service/src/main/java/com/ticketbooking/authservice/config/SecurityConfig.java`
- `auth-service/src/main/java/com/ticketbooking/authservice/service/AuthService.java`
- `auth-service/src/main/java/com/ticketbooking/authservice/Controller/AuthController.java`
- `auth-service/auth.http`

Runs on port `8081`, uses `auth_db`, handles registration, login, refresh-token rotation, logout, and JWT access tokens.

## 3. API Gateway

- `api-gateway/pom.xml`
- `api-gateway/src/main/java/com/ticketbooking/apigateway/ApiGatewayApplication.java`
- `api-gateway/src/main/java/com/ticketbooking/apigateway/config/RouteConfig.java`
- `api-gateway/src/main/java/com/ticketbooking/apigateway/filter/JwtAuthFilter.java`
- `api-gateway/src/main/resources/application.yaml`

Runs on port `8080`. Routes every API path to its service through Eureka, validates the JWT, and forwards `X-User-Id`, `X-User-Email`, and `X-User-Role`; `/api/auth/**` and `/actuator/health` are public.

## 4. Catalog Service

- `catalog-service/pom.xml`
- `catalog-service/src/main/java/com/ticketbooking/catalogservice/CatalogServiceApplication.java`
- `catalog-service/src/main/resources/application.yaml`
- `catalog-service/src/main/resources/db/migration/V1__init.sql`
- `catalog-service/src/main/java/com/ticketbooking/catalogservice/entity/Movie.java`
- `catalog-service/src/main/java/com/ticketbooking/catalogservice/entity/Venue.java`
- `catalog-service/src/main/java/com/ticketbooking/catalogservice/entity/Screen.java`
- `catalog-service/src/main/java/com/ticketbooking/catalogservice/entity/Show.java`
- `catalog-service/src/main/java/com/ticketbooking/catalogservice/repository/MovieRepository.java`
- `catalog-service/src/main/java/com/ticketbooking/catalogservice/repository/VenueRepository.java`
- `catalog-service/src/main/java/com/ticketbooking/catalogservice/repository/ScreenRepository.java`
- `catalog-service/src/main/java/com/ticketbooking/catalogservice/repository/ShowRepository.java`
- `catalog-service/src/main/java/com/ticketbooking/catalogservice/dto/MovieRequest.java`
- `catalog-service/src/main/java/com/ticketbooking/catalogservice/dto/VenueRequest.java`
- `catalog-service/src/main/java/com/ticketbooking/catalogservice/dto/ScreenRequest.java`
- `catalog-service/src/main/java/com/ticketbooking/catalogservice/dto/ShowRequest.java`
- `catalog-service/src/main/java/com/ticketbooking/catalogservice/dto/ScreenResponse.java`
- `catalog-service/src/main/java/com/ticketbooking/catalogservice/dto/ShowResponse.java`
- `catalog-service/src/main/java/com/ticketbooking/catalogservice/service/CatalogService.java`
- `catalog-service/src/main/java/com/ticketbooking/catalogservice/security/AdminInterceptor.java`
- `catalog-service/src/main/java/com/ticketbooking/catalogservice/config/WebConfig.java`
- `catalog-service/src/main/java/com/ticketbooking/catalogservice/controller/CatalogController.java`
- `catalog-service/src/main/java/com/ticketbooking/catalogservice/controller/AdminCatalogController.java`
- `catalog-service/src/test/java/com/ticketbooking/catalogservice/CatalogServiceApplicationTests.java`
- `catalog-service/catalog.http`

Runs on port `8082`, uses `catalog_db`, stores movies, venues, screens, and shows; browsing is open to logged-in users and writes are restricted to `ADMIN` through the `X-User-Role` header.

## 5. Seat Service

- `seat-service/pom.xml`
- `seat-service/src/main/java/com/ticketbooking/seatservice/SeatServiceApplication.java`
- `seat-service/src/main/resources/application.yaml`
- `seat-service/src/main/resources/db/migration/V1__init.sql`
- `seat-service/src/main/java/com/ticketbooking/seatservice/entity/SeatStatus.java`
- `seat-service/src/main/java/com/ticketbooking/seatservice/entity/ShowSeat.java`
- `seat-service/src/main/java/com/ticketbooking/seatservice/repository/ShowSeatRepository.java`
- `seat-service/src/main/java/com/ticketbooking/seatservice/dto/SeatGenerateRequest.java`
- `seat-service/src/main/java/com/ticketbooking/seatservice/dto/SeatLockRequest.java`
- `seat-service/src/main/java/com/ticketbooking/seatservice/dto/SeatConfirmRequest.java`
- `seat-service/src/main/java/com/ticketbooking/seatservice/dto/SeatReleaseRequest.java`
- `seat-service/src/main/java/com/ticketbooking/seatservice/dto/SeatResponse.java`
- `seat-service/src/main/java/com/ticketbooking/seatservice/exception/SeatNotFoundException.java`
- `seat-service/src/main/java/com/ticketbooking/seatservice/exception/SeatUnavailableException.java`
- `seat-service/src/main/java/com/ticketbooking/seatservice/config/RedisLockConfig.java`
- `seat-service/src/main/java/com/ticketbooking/seatservice/service/SeatService.java`
- `seat-service/src/main/java/com/ticketbooking/seatservice/controller/SeatController.java`
- `seat-service/src/test/java/com/ticketbooking/seatservice/SeatServiceApplicationTests.java`
- `seat-service/seat.http`

Runs on port `8083`, uses `seat_db` and Redis, generates the seat map for a show and holds the locking logic: `AVAILABLE → LOCKED → BOOKED` with a 600-second Redis TTL, optimistic locking, and a scheduled job that releases expired locks.

## 6. Booking Service

- `booking-service/pom.xml`
- `booking-service/src/main/java/com/ticketbooking/bookingservice/BookingServiceApplication.java`
- `booking-service/src/main/resources/application.yaml`
- `booking-service/src/main/resources/db/migration/V1__init.sql`
- `booking-service/src/main/java/com/ticketbooking/bookingservice/entity/Booking.java`
- `booking-service/src/main/java/com/ticketbooking/bookingservice/entity/BookingSeat.java`
- `booking-service/src/main/java/com/ticketbooking/bookingservice/entity/BookingStatus.java`
- `booking-service/src/main/java/com/ticketbooking/bookingservice/repository/BookingRepository.java`
- `booking-service/src/main/java/com/ticketbooking/bookingservice/dto/BookingRequest.java`
- `booking-service/src/main/java/com/ticketbooking/bookingservice/dto/BookingResponse.java`
- `booking-service/src/main/java/com/ticketbooking/bookingservice/dto/SeatLockRequest.java`
- `booking-service/src/main/java/com/ticketbooking/bookingservice/dto/SeatConfirmRequest.java`
- `booking-service/src/main/java/com/ticketbooking/bookingservice/dto/SeatReleaseRequest.java`
- `booking-service/src/main/java/com/ticketbooking/bookingservice/dto/SeatResponse.java`
- `booking-service/src/main/java/com/ticketbooking/bookingservice/dto/PaymentRequest.java`
- `booking-service/src/main/java/com/ticketbooking/bookingservice/dto/PaymentResponse.java`
- `booking-service/src/main/java/com/ticketbooking/bookingservice/dto/NotificationRequest.java`
- `booking-service/src/main/java/com/ticketbooking/bookingservice/dto/NotificationResponse.java`
- `booking-service/src/main/java/com/ticketbooking/bookingservice/client/SeatClient.java`
- `booking-service/src/main/java/com/ticketbooking/bookingservice/client/PaymentClient.java`
- `booking-service/src/main/java/com/ticketbooking/bookingservice/client/NotificationClient.java`
- `booking-service/src/main/java/com/ticketbooking/bookingservice/service/BookingService.java`
- `booking-service/src/main/java/com/ticketbooking/bookingservice/controller/BookingController.java`
- `booking-service/src/test/java/com/ticketbooking/bookingservice/BookingServiceApplicationTests.java`
- `booking-service/booking.http`

Runs on port `8084`, uses `booking_db`, coordinates the booking state machine (`PENDING → CONFIRMED / CANCELLED`) with Feign calls to Seat, Payment, and Notification, and compensates by releasing seats on failure or cancellation.

## 7. Payment Service

- `payment-service/pom.xml`
- `payment-service/src/main/java/com/ticketbooking/paymentservice/PaymentServiceApplication.java`
- `payment-service/src/main/resources/application.yaml`
- `payment-service/src/main/resources/db/migration/V1__init.sql`
- `payment-service/src/main/java/com/ticketbooking/paymentservice/entity/Payment.java`
- `payment-service/src/main/java/com/ticketbooking/paymentservice/entity/PaymentStatus.java`
- `payment-service/src/main/java/com/ticketbooking/paymentservice/repository/PaymentRepository.java`
- `payment-service/src/main/java/com/ticketbooking/paymentservice/dto/PaymentRequest.java`
- `payment-service/src/main/java/com/ticketbooking/paymentservice/dto/PaymentResponse.java`
- `payment-service/src/main/java/com/ticketbooking/paymentservice/config/PaymentConfig.java`
- `payment-service/src/main/java/com/ticketbooking/paymentservice/config/PaymentProperties.java`
- `payment-service/src/main/java/com/ticketbooking/paymentservice/service/PaymentService.java`
- `payment-service/src/main/java/com/ticketbooking/paymentservice/controller/PaymentController.java`
- `payment-service/src/test/java/com/ticketbooking/paymentservice/PaymentServiceApplicationTests.java`
- `payment-service/payment.http`

Runs on port `8085`, uses `payment_db`, and is a mock payment gateway that records a `SUCCESS` or `FAILED` result with a transaction ID for a booking.

## 8. Notification Service

- `notification-service/pom.xml`
- `notification-service/src/main/java/com/ticketbooking/notificationservice/NotificationServiceApplication.java`
- `notification-service/src/main/resources/application.yaml`
- `notification-service/src/main/resources/db/migration/V1__init.sql`
- `notification-service/src/main/java/com/ticketbooking/notificationservice/entity/Notification.java`
- `notification-service/src/main/java/com/ticketbooking/notificationservice/repository/NotificationRepository.java`
- `notification-service/src/main/java/com/ticketbooking/notificationservice/dto/NotificationRequest.java`
- `notification-service/src/main/java/com/ticketbooking/notificationservice/dto/NotificationResponse.java`
- `notification-service/src/main/java/com/ticketbooking/notificationservice/config/NotificationConfig.java`
- `notification-service/src/main/java/com/ticketbooking/notificationservice/service/NotificationService.java`
- `notification-service/src/main/java/com/ticketbooking/notificationservice/controller/NotificationController.java`
- `notification-service/src/test/java/com/ticketbooking/notificationservice/NotificationServiceApplicationTests.java`
- `notification-service/notification.http`

Runs on port `8086`, uses `notification_db`, records booking-confirmation notifications (mock email) and exposes them by ID or user ID.

## 9. Config Server

- `config-server/pom.xml`
- `config-server/src/main/java/com/ticketbooking/configserver/ConfigServerApplication.java`
- `config-server/src/main/resources/application.yaml`
- `config-server/src/main/resources/config/application.yaml`
- `config-server/src/main/resources/config/auth-service.yaml`
- `config-server/src/main/resources/config/catalog-service.yaml`
- `config-server/src/main/resources/config/seat-service.yaml`
- `config-server/src/main/resources/config/booking-service.yaml`
- `config-server/src/main/resources/config/payment-service.yaml`
- `config-server/src/main/resources/config/notification-service.yaml`
- `config-server/src/main/resources/config/api-gateway.yaml`
- `config-server/src/test/java/com/ticketbooking/configserver/ConfigServerApplicationTests.java`

Runs on port `8888` with the `native` profile and serves shared settings from `classpath:/config`; services still use their local `application.yaml` until Config Client is wired in.

## Planning reference

- `ticket-booking-microservices-chat.md` contains the full project plan and build order.

## Current status

All nine modules are built and compile cleanly (`mvn -DskipTests test-compile` passes for each):

1. Eureka Server (8761)
2. Auth Service (8081)
3. API Gateway (8080)
4. Catalog Service (8082)
5. Seat Service (8083)
6. Booking Service (8084)
7. Payment Service (8085)
8. Notification Service (8086)
9. Config Server (8888)

Details in `PROJECT_DETAILS.md`; run instructions in `HOW_TO_RUN.md`.

## Not yet implemented

- Kafka/RabbitMQ events (`PaymentSucceeded`, `PaymentFailed`, `BookingConfirmed`, `LockExpired`)
- Docker Compose
- Resilience4j circuit breakers, retries, and rate limiting
- Distributed tracing and monitoring (Micrometer, Zipkin, Prometheus/Grafana)
- Config Client wiring in the services
- 100-parallel-request concurrency test
