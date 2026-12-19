# Ticket Booking System (Microservices): Chat Notes

A record of the conversation about choosing and building a microservices project: a **ticket booking system with seat locking**, built with Spring Boot. Each section starts with the question asked, followed by the answer.

---

## 1. What would be the best project to build to learn microservices?

The best project is one with a real business flow that forces services to talk to each other, fail independently, and be deployed separately. An **order-processing system** is the classic choice because it hits almost every microservices concept naturally.

**Suggested services**
- **Auth/User service**: registration, login, JWT access and refresh tokens
- **Product/Inventory service**: catalog and stock
- **Order service**: creates orders and coordinates the flow
- **Payment service** (can be mocked)
- **Notification service**: email or SMS, triggered by events
- **API Gateway + Eureka**: routing, service discovery, and token validation at the gateway

**What makes it a good learning project**
1. **Database per service.** Don't share one DB. This forces you to handle data that lives in other services.
2. **Synchronous and asynchronous communication.** OpenFeign for calls like "check stock", Kafka or RabbitMQ for events like "order placed → notify, reduce stock".
3. **Distributed transactions.** The Saga pattern (compensating actions if payment fails).
4. **Resilience.** Resilience4j circuit breakers, retries, and timeouts.
5. **Docker Compose.** Run everything with one command, then optionally deploy to the cloud.
6. **Observability.** Centralized logging and distributed tracing (Micrometer with Zipkin).

Since ecom-mc already uses Feign, Eureka, and a Gateway, don't build another plain CRUD-over-REST version. Treat the next project as an upgrade: add async messaging, Saga handling, Docker, and resilience.

---

## 2. "The one that is unique"

Build a **Webhook Delivery Platform**, the kind of infrastructure that Stripe, GitHub, and Razorpay run internally. Other apps (tenants) register an endpoint URL and subscribe to event types. When an event is published, the platform delivers it reliably to every subscriber, with retries if their server is down.

**Services:** Tenant/Auth, Subscription, Event Ingest, Delivery Worker (HMAC-signed payloads), Retry/Dead-letter, Dashboard/Logs, API Gateway + Eureka.

**What you learn:** retries with backoff and dead-letter queues, idempotency, HMAC signature verification, per-endpoint circuit breakers, per-tenant rate limiting with Redis, and event-driven design.

Two other unusual options: a **ticket booking system with seat locking** (concurrency, Redis locks, expiring holds) and a **distributed job scheduler**.

**Decision:** build the ticket booking system with seat locking.

---

## 3. Overview: how to build the ticket booking system

### Core idea
Two people must never book the same seat. The flow is: **select seat → temporarily lock it (e.g. 5–10 min) → pay → confirm booking**. If payment doesn't happen in time, the lock expires and the seat is released.

### Services
| Service | Responsibility |
|---|---|
| **Auth/User** | Registration, login, JWT access and refresh tokens |
| **Catalog** | Movies/events, venues, shows, showtimes |
| **Seat/Inventory** | Seat map, seat status, **locking logic** (the heart of the project) |
| **Booking** | Creates bookings, coordinates the flow, booking state machine |
| **Payment** | Mock payment gateway, success/failure callbacks |
| **Notification** | Booking confirmation by email, triggered by events |
| **API Gateway + Eureka** | Routing, JWT validation, service discovery |

### Seat locking design
Seat states: `AVAILABLE → LOCKED → BOOKED`

1. **Redis lock with TTL.** `SET seat:{showId}:{seatId} {userId} NX EX 600`. `NX` means only one user can set it, and `EX` makes it auto-expire.
2. **DB as the source of truth.** On confirmation, mark the seat `BOOKED` with a **unique constraint** on `(show_id, seat_id)` as the final safety net.
3. **Optimistic locking.** A JPA `@Version` field catches concurrent updates.
4. **Multi-seat locking.** Lock several seats atomically (all or nothing), with a Lua script or Redisson's `MultiLock`.
5. **Expiry handling.** Redis keyspace notifications, or a scheduled job, release stale locks and expire abandoned bookings.

### Booking flow
1. The user picks seats, and the Seat service locks them in Redis.
2. The Booking service creates a booking with status `PENDING`.
3. The Payment service processes the payment (mocked) and publishes `PaymentSucceeded` or `PaymentFailed`.
4. On success, Seat marks the seats `BOOKED`, Booking becomes `CONFIRMED`, and Notification sends the email.
5. On failure or timeout, the seats are released and Booking becomes `CANCELLED` (a mini **Saga** with compensation).

### Tech stack
- Spring Boot, Spring Data JPA, Spring Security (JWT)
- Feign for sync calls, **Kafka or RabbitMQ** for events
- **Redis** for locks, plus **PostgreSQL or MySQL** with one database per service
- Resilience4j for circuit breakers and retries
- **Docker Compose** to run everything
- Spring AOP for audit logging

### Build order
1. **Week 1:** Auth, Catalog, Gateway, and Eureka.
2. **Week 2:** Seat service with the DB model, plus seat locking using Redis.
3. **Week 3:** Booking and Payment services, with the flow between them.
4. **Week 4:** Kafka events, Saga compensation, and expiry handling.
5. **Week 5:** Docker Compose, Resilience4j, and AOP logging.
6. **Week 6:** Concurrency testing, plus a simple frontend or Postman collection.

### Make it stand out
Write a **concurrency test** that fires 100 parallel requests at the same seat and shows exactly one succeeds. Put the result in the README.

Optional extras: a waiting-room queue for high-demand shows, a WebSocket for live seat-map updates, and dynamic pricing.

---

## 4. Will these concepts be used? (cloud config, load balancing, Resilience4j, event-driven architecture, distributed tracing and monitoring, microservices security, Docker and Kubernetes)

| Concept | Used? | Where in the ticket booking project |
|---|---|---|
| **Cloud Config** | Yes | A Config Server holds shared settings for every service (DB URLs, Redis host, lock TTL, JWT secret) in one Git repo. |
| **Load balancing** | Yes | Run 2–3 instances of the Seat or Booking service and let Spring Cloud LoadBalancer (with Eureka and the Gateway) spread requests. |
| **Resilience4j** | Yes | Circuit breaker and timeout on Booking → Payment, retries on transient failures, rate limiter on seat selection. |
| **Event-driven architecture** | Yes | `PaymentSucceeded`, `PaymentFailed`, `SeatsLocked`, `BookingConfirmed`, `LockExpired` over Kafka or RabbitMQ. |
| **Distributed tracing and monitoring** | Yes | Micrometer Tracing with Zipkin, plus Prometheus and Grafana metrics. |
| **Microservices security** | Yes | JWT validation at the Gateway, role checks, admin-only endpoints. |
| **Docker and Kubernetes** | Docker: definitely. Kubernetes: optional | Docker Compose runs the system locally. Kubernetes is a stretch goal. |

**Priority order if time is short:**
1. Docker, event-driven architecture, and Resilience4j.
2. Security, tracing, and load balancing.
3. Cloud Config.
4. Kubernetes (stretch goal; even a minikube or kind deployment is enough for a resume).

---

## 5. How many microservices do I require? (learning the concepts in parallel)

Start with **4 business services plus 2 infrastructure services**, and add the rest as you learn the matching concept.

### Phase 1: build now (6 projects)
| # | Service | Why now |
|---|---|---|
| 1 | **Eureka Server** | Service discovery |
| 2 | **API Gateway** | Single entry point, JWT validation |
| 3 | **Auth/User service** | Registration, login, JWT with refresh tokens |
| 4 | **Catalog service** | Movies/events, venues, shows |
| 5 | **Seat service** | Seat map and the locking logic |
| 6 | **Booking service** | Booking flow and state machine |

Keep payment as a simple internal step inside Booking for now.

### Phase 2: add as you learn
| Service | Add when you learn |
|---|---|
| **Payment service** (mock) | Resilience4j and event-driven architecture |
| **Notification service** | Event-driven architecture (Kafka/RabbitMQ) |
| **Config Server** | Cloud Config |

That makes **9 projects in total**.

### Database setup
Use **one database per service**, never shared tables:

- `auth_db`: `users`, `roles`, `refresh_tokens`
- `catalog_db`: `movies`, `venues`, `screens`, `shows`
- `seat_db`: `show_seats` (`id`, `show_id`, `seat_number`, `status`, `price`, `version`) with a **unique constraint on `(show_id, seat_number)`**
- `booking_db`: `bookings`, `booking_seats`

**Rules from day one:**
- Services reference each other by **ID only**, with no foreign keys across databases.
- Use `ddl-auto: validate` with **Flyway** migrations.
- Redis comes later, when you build the locking.

### Boilerplate checklist per service
1. Spring Initializr dependencies: Spring Web, Spring Data JPA, Validation, PostgreSQL driver, Lombok, Eureka Discovery Client, Actuator
2. Spring Security on Auth and Gateway
3. Package structure: `controller → service → repository → entity → dto → exception`
4. A global exception handler and a common response format
5. Ports: Eureka 8761, Gateway 8080, Auth 8081, Catalog 8082, Seat 8083, Booking 8084

---

## 6. Build the first service: Eureka Server

The first service is the **Eureka Server**. Every other service registers with it, so it has to exist first.

### Step 1: Create the project
In IntelliJ IDEA Ultimate: **File → New → Project → Spring Boot**
- **Name/Artifact:** `eureka-server`
- **Location:** a parent folder such as `ticket-booking-system/`
- **Language:** Java, **Type:** Maven, **Group:** `com.ticketbooking`
- **JDK:** 21 (or 17), **Packaging:** Jar
- **Dependency:** **Eureka Server** (under Spring Cloud Discovery)

Let Initializr pick the Spring Cloud version, since Spring Boot and Spring Cloud versions must match.

### Step 2: Enable the server

```java
package com.ticketbooking.eurekaserver;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.netflix.eureka.server.EnableEurekaServer;

@SpringBootApplication
@EnableEurekaServer
public class EurekaServerApplication {

    public static void main(String[] args) {
        SpringApplication.run(EurekaServerApplication.class, args);
    }
}
```

### Step 3: Configure it
`application.yml`:

```yaml
server:
  port: 8761

spring:
  application:
    name: eureka-server

eureka:
  client:
    register-with-eureka: false
    fetch-registry: false
```

By default every Eureka server also acts as a client and tries to register with another Eureka server. With a single server, those two settings turn that off and avoid connection errors in the logs.

### Step 4: Run and verify
Run `EurekaServerApplication` and open **http://localhost:8761**. You should see the Eureka dashboard with an empty list of registered instances, which is correct for now.

### Common problems
| Problem | Fix |
|---|---|
| Port 8761 already in use | Stop the other process or change `server.port` |
| Dependency errors on startup | Make sure you picked **Eureka Server**, not Eureka Discovery Client |
| Red self-preservation warning on the dashboard | Normal in local development |

### IntelliJ Ultimate features useful for this project
| Feature | How it helps |
|---|---|
| **Services tool window** (`Alt+8`) | Start, stop, and view logs for all Spring Boot apps in one panel |
| **Multi-module setup** | Add each new service via **File → New → Module** so they all live in one window |
| **Database tool window** | Browse tables and run queries against `auth_db`, `seat_db`, etc. |
| **HTTP Client** | `.http` files to test endpoints, kept in the repo as living API docs |
| **Docker integration** | Run and manage containers and Compose files |
| **Spring tool windows** | Beans, endpoints, and `application.yml` property autocomplete |

---

## 7. What are the dependencies to add?

For the **Eureka Server**: only **Eureka Server** (Actuator is optional).

| Service | Dependencies to select |
|---|---|
| **API Gateway** | Gateway (reactive), Eureka Discovery Client, Actuator |
| **Auth** | Spring Web, Spring Data JPA, Spring Security, Validation, PostgreSQL Driver, Lombok, Eureka Discovery Client, Actuator, Flyway Migration |
| **Catalog** | Spring Web, Spring Data JPA, Validation, PostgreSQL Driver, Lombok, Eureka Discovery Client, Actuator, Flyway Migration |
| **Seat** | Same as Catalog (Redis comes later) |
| **Booking** | Same as Catalog, plus **OpenFeign** |

Notes:
- **Don't add Spring Web to the Gateway.** Spring Cloud Gateway is reactive (WebFlux), and the two conflict.
- **JWT isn't in the picker.** Add `jjwt` manually to `pom.xml` for Auth and the Gateway.
- Use the MySQL driver instead if you choose MySQL.
- Added later, as you learn each concept: Resilience4j, Kafka or RabbitMQ, Redis, Config Client, Micrometer Tracing with the Zipkin reporter.

---

## 8. Build the next service: Auth Service

The Auth service handles registration, login, and JWT access and refresh tokens. It runs on port **8081** and uses `auth_db`.

Auth only **issues** tokens. The API Gateway **validates** them for every other service, so Auth needs no JWT filter.

### Step 1: Create the database
Install PostgreSQL locally (or run `docker run --name pg -e POSTGRES_PASSWORD=postgres -p 5432:5432 -d postgres`), then:

```sql
CREATE DATABASE auth_db;
```

### Step 2: Create the module
**File → New → Module → Spring Boot**
- **Name/Artifact:** `auth-service`, **Group:** `com.ticketbooking`, Maven, Java 21
- **Spring Boot version:** the latest **3.5.x** if listed (the snippets target Spring Boot 3)
- **Dependencies:** Spring Web, Spring Data JPA, Spring Security, Validation, PostgreSQL Driver, Lombok, Eureka Discovery Client, Actuator, Flyway Migration

Add to `pom.xml`, then reload Maven:

```xml
<dependency>
    <groupId>io.jsonwebtoken</groupId>
    <artifactId>jjwt-api</artifactId>
    <version>0.12.6</version>
</dependency>
<dependency>
    <groupId>io.jsonwebtoken</groupId>
    <artifactId>jjwt-impl</artifactId>
    <version>0.12.6</version>
    <scope>runtime</scope>
</dependency>
<dependency>
    <groupId>io.jsonwebtoken</groupId>
    <artifactId>jjwt-jackson</artifactId>
    <version>0.12.6</version>
    <scope>runtime</scope>
</dependency>
<dependency>
    <groupId>org.flywaydb</groupId>
    <artifactId>flyway-database-postgresql</artifactId>
</dependency>
```

### Step 3: `application.yml`
Generate a secret first with `openssl rand -base64 32`.

```yaml
server:
  port: 8081

spring:
  application:
    name: auth-service
  datasource:
    url: jdbc:postgresql://localhost:5432/auth_db
    username: postgres
    password: postgres
  jpa:
    hibernate:
      ddl-auto: validate
    open-in-view: false

eureka:
  client:
    service-url:
      defaultZone: http://localhost:8761/eureka

app:
  jwt:
    secret: PASTE_YOUR_BASE64_SECRET_HERE
    access-expiration-ms: 900000        # 15 minutes
    refresh-expiration-ms: 604800000    # 7 days
```

`ddl-auto: validate` means Hibernate never creates tables. It only checks that entities match the schema, and Flyway owns the schema.

### Step 4: Flyway migration
`src/main/resources/db/migration/V1__init.sql`:

```sql
CREATE TABLE users (
    id         BIGSERIAL PRIMARY KEY,
    name       VARCHAR(100) NOT NULL,
    email      VARCHAR(150) NOT NULL UNIQUE,
    password   VARCHAR(255) NOT NULL,
    role       VARCHAR(20)  NOT NULL,
    created_at TIMESTAMP    NOT NULL DEFAULT now()
);

CREATE TABLE refresh_tokens (
    id          BIGSERIAL PRIMARY KEY,
    token       VARCHAR(100) NOT NULL UNIQUE,
    user_id     BIGINT       NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    expiry_date TIMESTAMP    NOT NULL
);
```

The table is named `users` because `user` is a reserved word in PostgreSQL.

### Step 5: Package structure
Under `com.ticketbooking.authservice`: `config`, `controller`, `dto`, `entity`, `repository`, `security`, `service`.

### Step 6: Entities

```java
// entity/Role.java
package com.ticketbooking.authservice.entity;

public enum Role { USER, ADMIN }
```

```java
// entity/User.java
package com.ticketbooking.authservice.entity;

import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "users")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String name;

    @Column(unique = true)
    private String email;

    private String password;

    @Enumerated(EnumType.STRING)
    private Role role;

    @Column(name = "created_at")
    private LocalDateTime createdAt;

    @PrePersist
    void onCreate() { this.createdAt = LocalDateTime.now(); }
}
```

```java
// entity/RefreshToken.java
package com.ticketbooking.authservice.entity;

import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "refresh_tokens")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class RefreshToken {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(unique = true)
    private String token;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id")
    private User user;

    @Column(name = "expiry_date")
    private LocalDateTime expiryDate;
}
```

### Step 7: Repositories

```java
// repository/UserRepository.java
package com.ticketbooking.authservice.repository;

import com.ticketbooking.authservice.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long> {
    Optional<User> findByEmail(String email);
    boolean existsByEmail(String email);
}
```

```java
// repository/RefreshTokenRepository.java
package com.ticketbooking.authservice.repository;

import com.ticketbooking.authservice.entity.RefreshToken;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface RefreshTokenRepository extends JpaRepository<RefreshToken, Long> {
    Optional<RefreshToken> findByToken(String token);
}
```

### Step 8: DTOs

```java
// dto/RegisterRequest.java
package com.ticketbooking.authservice.dto;

import jakarta.validation.constraints.*;

public record RegisterRequest(
        @NotBlank String name,
        @NotBlank @Email String email,
        @NotBlank @Size(min = 8, message = "Password must be at least 8 characters") String password) {}
```

```java
// dto/LoginRequest.java
package com.ticketbooking.authservice.dto;

import jakarta.validation.constraints.*;

public record LoginRequest(@NotBlank @Email String email, @NotBlank String password) {}
```

```java
// dto/RefreshRequest.java
package com.ticketbooking.authservice.dto;

import jakarta.validation.constraints.NotBlank;

public record RefreshRequest(@NotBlank String refreshToken) {}
```

```java
// dto/AuthResponse.java
package com.ticketbooking.authservice.dto;

public record AuthResponse(String accessToken, String refreshToken, String tokenType) {
    public AuthResponse(String accessToken, String refreshToken) {
        this(accessToken, refreshToken, "Bearer");
    }
}
```

### Step 9: JWT service
The `userId` and `role` claims are what the Gateway passes on to other services.

```java
// security/JwtService.java
package com.ticketbooking.authservice.security;

import com.ticketbooking.authservice.entity.User;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.util.Date;

@Service
public class JwtService {

    private final SecretKey key;
    private final long accessExpirationMs;

    public JwtService(@Value("${app.jwt.secret}") String secret,
                      @Value("${app.jwt.access-expiration-ms}") long accessExpirationMs) {
        this.key = Keys.hmacShaKeyFor(Decoders.BASE64.decode(secret));
        this.accessExpirationMs = accessExpirationMs;
    }

    public String generateAccessToken(User user) {
        Date now = new Date();
        return Jwts.builder()
                .subject(user.getEmail())
                .claim("userId", user.getId())
                .claim("role", user.getRole().name())
                .issuedAt(now)
                .expiration(new Date(now.getTime() + accessExpirationMs))
                .signWith(key)
                .compact();
    }

    public Claims parse(String token) {
        return Jwts.parser().verifyWith(key).build()
                .parseSignedClaims(token).getPayload();
    }
}
```

### Step 10: Security config

```java
// config/SecurityConfig.java
package com.ticketbooking.authservice.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
public class SecurityConfig {

    @Bean
    SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http.csrf(csrf -> csrf.disable())
            .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .authorizeHttpRequests(auth -> auth
                .requestMatchers("/api/auth/**", "/actuator/health").permitAll()
                .anyRequest().authenticated());
        return http.build();
    }

    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
}
```

### Step 11: Auth service logic
**Refresh token rotation:** every time a refresh token is used, it is deleted and a new one is issued, so a stolen token can only be used once.

```java
// service/AuthService.java
package com.ticketbooking.authservice.service;

import com.ticketbooking.authservice.dto.*;
import com.ticketbooking.authservice.entity.*;
import com.ticketbooking.authservice.repository.*;
import com.ticketbooking.authservice.security.JwtService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final UserRepository userRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    @Value("${app.jwt.refresh-expiration-ms}")
    private long refreshExpirationMs;

    @Transactional
    public void register(RegisterRequest req) {
        if (userRepository.existsByEmail(req.email())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Email already registered");
        }
        userRepository.save(User.builder()
                .name(req.name())
                .email(req.email())
                .password(passwordEncoder.encode(req.password()))
                .role(Role.USER)
                .build());
    }

    @Transactional
    public AuthResponse login(LoginRequest req) {
        User user = userRepository.findByEmail(req.email())
                .filter(u -> passwordEncoder.matches(req.password(), u.getPassword()))
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.UNAUTHORIZED, "Invalid email or password"));
        return issueTokens(user);
    }

    @Transactional
    public AuthResponse refresh(RefreshRequest req) {
        RefreshToken stored = refreshTokenRepository.findByToken(req.refreshToken())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.UNAUTHORIZED, "Invalid refresh token"));

        refreshTokenRepository.delete(stored);   // rotation: old token is single-use

        if (stored.getExpiryDate().isBefore(LocalDateTime.now())) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Refresh token expired");
        }
        return issueTokens(stored.getUser());
    }

    @Transactional
    public void logout(RefreshRequest req) {
        refreshTokenRepository.findByToken(req.refreshToken())
                .ifPresent(refreshTokenRepository::delete);
    }

    private AuthResponse issueTokens(User user) {
        RefreshToken refreshToken = refreshTokenRepository.save(RefreshToken.builder()
                .token(UUID.randomUUID().toString())
                .user(user)
                .expiryDate(LocalDateTime.now().plusSeconds(refreshExpirationMs / 1000))
                .build());
        return new AuthResponse(jwtService.generateAccessToken(user), refreshToken.getToken());
    }
}
```

### Step 12: Controller

```java
// controller/AuthController.java
package com.ticketbooking.authservice.controller;

import com.ticketbooking.authservice.dto.*;
import com.ticketbooking.authservice.service.AuthService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;

    @PostMapping("/register")
    public ResponseEntity<Void> register(@Valid @RequestBody RegisterRequest req) {
        authService.register(req);
        return ResponseEntity.status(HttpStatus.CREATED).build();
    }

    @PostMapping("/login")
    public AuthResponse login(@Valid @RequestBody LoginRequest req) {
        return authService.login(req);
    }

    @PostMapping("/refresh")
    public AuthResponse refresh(@Valid @RequestBody RefreshRequest req) {
        return authService.refresh(req);
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(@Valid @RequestBody RefreshRequest req) {
        authService.logout(req);
        return ResponseEntity.noContent().build();
    }
}
```

### Step 13: Run and test
1. Start **Eureka Server**, then **AuthServiceApplication**.
2. Open `http://localhost:8761` and confirm `AUTH-SERVICE` is registered.
3. In IntelliJ, create `auth.http`:

```http
### Register
POST http://localhost:8081/api/auth/register
Content-Type: application/json

{ "name": "Rakesh", "email": "rakesh@test.com", "password": "password123" }

### Login
POST http://localhost:8081/api/auth/login
Content-Type: application/json

{ "email": "rakesh@test.com", "password": "password123" }

### Refresh (paste the refreshToken from login)
POST http://localhost:8081/api/auth/refresh
Content-Type: application/json

{ "refreshToken": "PASTE_HERE" }
```

Paste the access token into [jwt.io](https://jwt.io) to see the `userId` and `role` claims, and check the `users` and `refresh_tokens` tables in the Database tool window.

### Common problems
| Problem | Fix |
|---|---|
| `Schema-validation: wrong column type` | Entity and SQL disagree. Check column names and types. |
| `FlywayException: Unsupported Database` | The `flyway-database-postgresql` dependency is missing. |
| `WeakKeyException` | The secret is shorter than 256 bits. Regenerate with `openssl rand -base64 32`. |
| Log says "Using generated security password" | Harmless. |
| 401 or 403 on `/api/auth/**` | Check the path matchers in `SecurityConfig`. |
| Not showing in Eureka | Check the Eureka client dependency and that the Eureka server is running first. |

---

## 9. Build the next service: API Gateway

The Gateway runs on port **8080**. It is the single entry point for all clients: it routes requests to the right service, validates the JWT, and passes the user's identity to the services behind it.

1. The client sends `Authorization: Bearer <token>` to the Gateway.
2. The Gateway verifies the token's signature and expiry, then forwards the request with `X-User-Id` and `X-User-Role` headers.
3. Catalog, Seat, and Booking just read those headers and never touch JWTs themselves.

### Step 1: Create the module
**File → New → Module → Spring Boot**
- **Name/Artifact:** `api-gateway`, **Group:** `com.ticketbooking`, Maven, same Java and Spring Boot version as Auth
- **Dependencies:** **Reactive Gateway**, **Eureka Discovery Client**, **Actuator**

**Do not add Spring Web.** Gateway is built on WebFlux, and the two conflict. If you see "Spring MVC found on classpath, which is incompatible with Spring Cloud Gateway", remove `spring-boot-starter-web`.

Add the JWT library to `pom.xml` (same version as Auth):

```xml
<dependency>
    <groupId>io.jsonwebtoken</groupId>
    <artifactId>jjwt-api</artifactId>
    <version>0.12.6</version>
</dependency>
<dependency>
    <groupId>io.jsonwebtoken</groupId>
    <artifactId>jjwt-impl</artifactId>
    <version>0.12.6</version>
    <scope>runtime</scope>
</dependency>
<dependency>
    <groupId>io.jsonwebtoken</groupId>
    <artifactId>jjwt-jackson</artifactId>
    <version>0.12.6</version>
    <scope>runtime</scope>
</dependency>
```

### Step 2: `application.yml`

```yaml
server:
  port: 8080

spring:
  application:
    name: api-gateway

eureka:
  client:
    service-url:
      defaultZone: http://localhost:8761/eureka

management:
  endpoints:
    web:
      exposure:
        include: health

app:
  jwt:
    secret: PASTE_THE_SAME_SECRET_AS_AUTH_SERVICE
```

**The secret must be identical to the one in `auth-service`.** Auth signs tokens with it and the Gateway verifies them with it. Having the same secret copied into two files is exactly the problem Cloud Config solves.

### Step 3: Routes
Routes are defined in Java rather than YAML, because the Gateway YAML property prefix changed across Spring Cloud versions, while the Java DSL works across versions.

```java
// config/RouteConfig.java
package com.ticketbooking.apigateway.config;

import org.springframework.cloud.gateway.route.RouteLocator;
import org.springframework.cloud.gateway.route.builder.RouteLocatorBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RouteConfig {

    @Bean
    RouteLocator routes(RouteLocatorBuilder builder) {
        return builder.routes()
                .route("auth-service", r -> r.path("/api/auth/**")
                        .uri("lb://auth-service"))
                .route("catalog-service", r -> r.path("/api/catalog/**")
                        .uri("lb://catalog-service"))
                // add seat-service and booking-service here as you build them
                .build();
    }
}
```

`lb://auth-service` means "ask Eureka for an instance of `auth-service` and load balance across them". The name must match that service's `spring.application.name`.

### Step 4: JWT filter

```java
// filter/JwtAuthFilter.java
package com.ticketbooking.apigateway.filter;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import javax.crypto.SecretKey;
import java.util.List;

@Component
public class JwtAuthFilter implements GlobalFilter, Ordered {

    private static final List<String> PUBLIC_PATHS = List.of("/api/auth/", "/actuator/health");

    private final SecretKey key;

    public JwtAuthFilter(@Value("${app.jwt.secret}") String secret) {
        this.key = Keys.hmacShaKeyFor(Decoders.BASE64.decode(secret));
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        ServerHttpRequest request = exchange.getRequest();

        // 1. Remove identity headers a client may have sent, so they can't be spoofed
        ServerHttpRequest.Builder builder = request.mutate().headers(h -> {
            h.remove("X-User-Id");
            h.remove("X-User-Role");
            h.remove("X-User-Email");
        });

        // 2. Public paths (login, register, refresh) pass through without a token
        String path = request.getURI().getPath();
        if (PUBLIC_PATHS.stream().anyMatch(path::startsWith)) {
            return chain.filter(exchange.mutate().request(builder.build()).build());
        }

        // 3. Everything else needs a valid Bearer token
        String authHeader = request.getHeaders().getFirst(HttpHeaders.AUTHORIZATION);
        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            return unauthorized(exchange);
        }

        try {
            Claims claims = Jwts.parser().verifyWith(key).build()
                    .parseSignedClaims(authHeader.substring(7))
                    .getPayload();

            builder.header("X-User-Id", String.valueOf(claims.get("userId")));
            builder.header("X-User-Email", claims.getSubject());
            builder.header("X-User-Role", String.valueOf(claims.get("role")));
        } catch (JwtException | IllegalArgumentException e) {
            return unauthorized(exchange);   // bad signature, expired, malformed
        }

        return chain.filter(exchange.mutate().request(builder.build()).build());
    }

    private Mono<Void> unauthorized(ServerWebExchange exchange) {
        exchange.getResponse().setStatusCode(HttpStatus.UNAUTHORIZED);
        return exchange.getResponse().setComplete();
    }

    @Override
    public int getOrder() {
        return Ordered.HIGHEST_PRECEDENCE;
    }
}
```

Step 1 in the filter matters for security: without stripping those headers, a client could send `X-User-Role: ADMIN` and downstream services would trust it.

### Step 5: Run and test
Start the services in this order: **Eureka → Auth → Gateway**. Confirm `AUTH-SERVICE` and `API-GATEWAY` are registered at `http://localhost:8761`.

`gateway.http`:

```http
### 1. Login through the gateway (public, no token needed)
POST http://localhost:8080/api/auth/login
Content-Type: application/json

{ "email": "rakesh@test.com", "password": "password123" }

### 2. Protected route, NO token  → expect 401
GET http://localhost:8080/api/catalog/movies

### 3. Protected route, WITH token → expect 503 (filter passed, Catalog doesn't exist yet)
GET http://localhost:8080/api/catalog/movies
Authorization: Bearer PASTE_ACCESS_TOKEN_HERE

### 4. Protected route, tampered token → expect 401
GET http://localhost:8080/api/catalog/movies
Authorization: Bearer abc.def.ghi
```

A 503 on request 3 is the **success case**: the token was accepted and the Gateway tried to find `catalog-service` in Eureka, which doesn't exist yet.

### Common problems
| Problem | Fix |
|---|---|
| Startup error about Spring MVC on the classpath | Remove `spring-boot-starter-web` from the Gateway's `pom.xml`. |
| 503 "Unable to find instance for auth-service" | Eureka registration takes up to about 30 seconds. Also check the service name. |
| Valid token returns 401 | `app.jwt.secret` differs between Auth and the Gateway. |
| Login works on 8081 but not on 8080 | Check the route path in `RouteConfig` and that Auth is registered in Eureka. |
| Expired token | Access tokens last 15 minutes. Log in again or call `/api/auth/refresh`. |

**Security note:** Auth, and later Catalog, Seat, and Booking, are still reachable directly on their own ports, bypassing the Gateway. That is fine for local development. Locking down direct access comes later with Docker and microservices security.

---

## 10. Build the next service: Catalog Service

The Catalog service holds movies, venues, screens, and shows. It runs on port **8082** with its own `catalog_db`.

**Design:**
- Any logged-in user can browse movies, venues, and shows.
- Only `ADMIN` can create them. The service reads `X-User-Role`, which the Gateway sets after verifying the JWT.
- Each screen stores `rowCount` and `seatsPerRow`, which the Seat service will use later to generate seats for a show.

### Step 1: Create the database
```sql
CREATE DATABASE catalog_db;
```

### Step 2: Create the module
**File → New → Module → Spring Boot**
- **Name/Artifact:** `catalog-service`, **Group:** `com.ticketbooking`, Maven, same Java and Spring Boot version as the others
- **Dependencies:** Spring Web, Spring Data JPA, Validation, PostgreSQL Driver, Lombok, Eureka Discovery Client, Actuator, Flyway Migration

Add to `pom.xml`, then reload Maven:

```xml
<dependency>
    <groupId>org.flywaydb</groupId>
    <artifactId>flyway-database-postgresql</artifactId>
</dependency>
```

There is no Spring Security here. The Gateway is the security layer, and this service trusts its headers.

### Step 3: `application.yml`
```yaml
server:
  port: 8082

spring:
  application:
    name: catalog-service
  datasource:
    url: jdbc:postgresql://localhost:5432/catalog_db
    username: postgres
    password: postgres
  jpa:
    hibernate:
      ddl-auto: validate
    open-in-view: false

eureka:
  client:
    service-url:
      defaultZone: http://localhost:8761/eureka
```

### Step 4: Flyway migration
`src/main/resources/db/migration/V1__init.sql`:

```sql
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
```

Foreign keys are fine here because all four tables live in the same service's database. What to avoid is a foreign key pointing at another service's database.

### Step 5: Package structure
Under `com.ticketbooking.catalogservice`: `config`, `controller`, `dto`, `entity`, `repository`, `security`, `service`.

### Step 6: Entities

```java
// entity/Movie.java
package com.ticketbooking.catalogservice.entity;

import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDate;

@Entity
@Table(name = "movies")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class Movie {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private String title;
    private String description;
    private String language;
    private String genre;
    @Column(name = "duration_minutes")
    private Integer durationMinutes;
    @Column(name = "release_date")
    private LocalDate releaseDate;
}
```

```java
// entity/Venue.java
package com.ticketbooking.catalogservice.entity;

import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "venues")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class Venue {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private String name;
    private String city;
    private String address;
}
```

```java
// entity/Screen.java
package com.ticketbooking.catalogservice.entity;

import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "screens")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class Screen {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "venue_id")
    private Venue venue;

    private String name;

    @Column(name = "row_count")
    private Integer rowCount;

    @Column(name = "seats_per_row")
    private Integer seatsPerRow;
}
```

```java
// entity/Show.java
package com.ticketbooking.catalogservice.entity;

import jakarta.persistence.*;
import lombok.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "shows")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class Show {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "movie_id")
    private Movie movie;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "screen_id")
    private Screen screen;

    @Column(name = "start_time")
    private LocalDateTime startTime;

    private BigDecimal price;
}
```

### Step 7: Repositories

```java
// repository/MovieRepository.java
package com.ticketbooking.catalogservice.repository;

import com.ticketbooking.catalogservice.entity.Movie;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MovieRepository extends JpaRepository<Movie, Long> {}
```

```java
// repository/VenueRepository.java
package com.ticketbooking.catalogservice.repository;

import com.ticketbooking.catalogservice.entity.Venue;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface VenueRepository extends JpaRepository<Venue, Long> {
    List<Venue> findByCityIgnoreCase(String city);
}
```

```java
// repository/ScreenRepository.java
package com.ticketbooking.catalogservice.repository;

import com.ticketbooking.catalogservice.entity.Screen;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ScreenRepository extends JpaRepository<Screen, Long> {}
```

The show queries use `join fetch` to load the movie, screen, and venue in a single query, avoiding the N+1 problem.

```java
// repository/ShowRepository.java
package com.ticketbooking.catalogservice.repository;

import com.ticketbooking.catalogservice.entity.Show;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;

public interface ShowRepository extends JpaRepository<Show, Long> {

    boolean existsByScreenIdAndStartTime(Long screenId, LocalDateTime startTime);

    @Query("""
           select s from Show s
           join fetch s.movie
           join fetch s.screen sc
           join fetch sc.venue
           where s.movie.id = :movieId and s.startTime > :now
           order by s.startTime
           """)
    List<Show> findUpcomingByMovie(@Param("movieId") Long movieId,
                                   @Param("now") LocalDateTime now);

    @Query("""
           select s from Show s
           join fetch s.movie
           join fetch s.screen sc
           join fetch sc.venue v
           where s.movie.id = :movieId and s.startTime > :now
             and lower(v.city) = lower(:city)
           order by s.startTime
           """)
    List<Show> findUpcomingByMovieAndCity(@Param("movieId") Long movieId,
                                          @Param("city") String city,
                                          @Param("now") LocalDateTime now);
}
```

Two separate queries are used instead of one with an optional city, because a `:city is null` check can fail on PostgreSQL with "could not determine data type".

### Step 8: DTOs

```java
// dto/MovieRequest.java
package com.ticketbooking.catalogservice.dto;

import jakarta.validation.constraints.*;
import java.time.LocalDate;

public record MovieRequest(
        @NotBlank String title,
        String description,
        @NotBlank String language,
        @NotBlank String genre,
        @NotNull @Positive Integer durationMinutes,
        LocalDate releaseDate) {}
```

```java
// dto/VenueRequest.java
package com.ticketbooking.catalogservice.dto;

import jakarta.validation.constraints.NotBlank;

public record VenueRequest(@NotBlank String name, @NotBlank String city, @NotBlank String address) {}
```

```java
// dto/ScreenRequest.java
package com.ticketbooking.catalogservice.dto;

import jakarta.validation.constraints.*;

public record ScreenRequest(
        @NotNull Long venueId,
        @NotBlank String name,
        @NotNull @Min(1) @Max(26) Integer rowCount,        // rows A..Z
        @NotNull @Min(1) @Max(50) Integer seatsPerRow) {}
```

```java
// dto/ShowRequest.java
package com.ticketbooking.catalogservice.dto;

import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;

public record ShowRequest(
        @NotNull Long movieId,
        @NotNull Long screenId,
        @NotNull @Future LocalDateTime startTime,
        @NotNull @Positive BigDecimal price) {}
```

```java
// dto/ScreenResponse.java
package com.ticketbooking.catalogservice.dto;

public record ScreenResponse(Long id, Long venueId, String venueName,
                             String name, Integer rowCount, Integer seatsPerRow) {}
```

```java
// dto/ShowResponse.java
package com.ticketbooking.catalogservice.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record ShowResponse(Long id, Long movieId, String movieTitle,
                           Long screenId, String screenName,
                           String venueName, String city,
                           LocalDateTime startTime, BigDecimal price,
                           Integer rowCount, Integer seatsPerRow) {}
```

### Step 9: Service

```java
// service/CatalogService.java
package com.ticketbooking.catalogservice.service;

import com.ticketbooking.catalogservice.dto.*;
import com.ticketbooking.catalogservice.entity.*;
import com.ticketbooking.catalogservice.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CatalogService {

    private final MovieRepository movieRepository;
    private final VenueRepository venueRepository;
    private final ScreenRepository screenRepository;
    private final ShowRepository showRepository;

    // ---------- Movies ----------
    @Transactional
    public Movie createMovie(MovieRequest r) {
        return movieRepository.save(Movie.builder()
                .title(r.title()).description(r.description())
                .language(r.language()).genre(r.genre())
                .durationMinutes(r.durationMinutes()).releaseDate(r.releaseDate())
                .build());
    }

    public List<Movie> getMovies() {
        return movieRepository.findAll();
    }

    public Movie getMovie(Long id) {
        return movieRepository.findById(id).orElseThrow(() -> notFound("Movie", id));
    }

    // ---------- Venues ----------
    @Transactional
    public Venue createVenue(VenueRequest r) {
        return venueRepository.save(Venue.builder()
                .name(r.name()).city(r.city()).address(r.address()).build());
    }

    public List<Venue> getVenues(String city) {
        return (city == null || city.isBlank())
                ? venueRepository.findAll()
                : venueRepository.findByCityIgnoreCase(city);
    }

    // ---------- Screens ----------
    @Transactional
    public ScreenResponse createScreen(ScreenRequest r) {
        Venue venue = venueRepository.findById(r.venueId())
                .orElseThrow(() -> notFound("Venue", r.venueId()));
        Screen screen = screenRepository.save(Screen.builder()
                .venue(venue).name(r.name())
                .rowCount(r.rowCount()).seatsPerRow(r.seatsPerRow()).build());
        return new ScreenResponse(screen.getId(), venue.getId(), venue.getName(),
                screen.getName(), screen.getRowCount(), screen.getSeatsPerRow());
    }

    // ---------- Shows ----------
    @Transactional
    public ShowResponse createShow(ShowRequest r) {
        Movie movie = movieRepository.findById(r.movieId())
                .orElseThrow(() -> notFound("Movie", r.movieId()));
        Screen screen = screenRepository.findById(r.screenId())
                .orElseThrow(() -> notFound("Screen", r.screenId()));

        if (showRepository.existsByScreenIdAndStartTime(r.screenId(), r.startTime())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "A show already starts at that time on this screen");
        }
        Show show = showRepository.save(Show.builder()
                .movie(movie).screen(screen)
                .startTime(r.startTime()).price(r.price()).build());
        return toResponse(show);
    }

    public List<ShowResponse> getShows(Long movieId, String city) {
        LocalDateTime now = LocalDateTime.now();
        List<Show> shows = (city == null || city.isBlank())
                ? showRepository.findUpcomingByMovie(movieId, now)
                : showRepository.findUpcomingByMovieAndCity(movieId, city, now);
        return shows.stream().map(this::toResponse).toList();
    }

    public ShowResponse getShow(Long id) {
        return toResponse(showRepository.findById(id).orElseThrow(() -> notFound("Show", id)));
    }

    // ---------- helpers ----------
    private ShowResponse toResponse(Show s) {
        Screen sc = s.getScreen();
        return new ShowResponse(s.getId(), s.getMovie().getId(), s.getMovie().getTitle(),
                sc.getId(), sc.getName(), sc.getVenue().getName(), sc.getVenue().getCity(),
                s.getStartTime(), s.getPrice(), sc.getRowCount(), sc.getSeatsPerRow());
    }

    private ResponseStatusException notFound(String what, Long id) {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, what + " " + id + " not found");
    }
}
```

Reads are mapped to DTOs inside the `@Transactional` methods, because `open-in-view` is off and touching a lazy relation afterwards would throw a `LazyInitializationException`.

### Step 10: Admin check

```java
// security/AdminInterceptor.java
package com.ticketbooking.catalogservice.security;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

@Component
public class AdminInterceptor implements HandlerInterceptor {

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response,
                             Object handler) throws Exception {
        if (!"ADMIN".equals(request.getHeader("X-User-Role"))) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN, "Admin access required");
            return false;
        }
        return true;
    }
}
```

```java
// config/WebConfig.java
package com.ticketbooking.catalogservice.config;

import com.ticketbooking.catalogservice.security.AdminInterceptor;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
@RequiredArgsConstructor
public class WebConfig implements WebMvcConfigurer {

    private final AdminInterceptor adminInterceptor;

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(adminInterceptor).addPathPatterns("/api/catalog/admin/**");
    }
}
```

### Step 11: Controllers

```java
// controller/CatalogController.java
package com.ticketbooking.catalogservice.controller;

import com.ticketbooking.catalogservice.dto.ShowResponse;
import com.ticketbooking.catalogservice.entity.*;
import com.ticketbooking.catalogservice.service.CatalogService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/catalog")
@RequiredArgsConstructor
public class CatalogController {

    private final CatalogService catalogService;

    @GetMapping("/movies")
    public List<Movie> movies() { return catalogService.getMovies(); }

    @GetMapping("/movies/{id}")
    public Movie movie(@PathVariable Long id) { return catalogService.getMovie(id); }

    @GetMapping("/venues")
    public List<Venue> venues(@RequestParam(required = false) String city) {
        return catalogService.getVenues(city);
    }

    @GetMapping("/shows")
    public List<ShowResponse> shows(@RequestParam Long movieId,
                                    @RequestParam(required = false) String city) {
        return catalogService.getShows(movieId, city);
    }

    @GetMapping("/shows/{id}")
    public ShowResponse show(@PathVariable Long id) { return catalogService.getShow(id); }
}
```

```java
// controller/AdminCatalogController.java
package com.ticketbooking.catalogservice.controller;

import com.ticketbooking.catalogservice.dto.*;
import com.ticketbooking.catalogservice.entity.*;
import com.ticketbooking.catalogservice.service.CatalogService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/catalog/admin")
@RequiredArgsConstructor
public class AdminCatalogController {

    private final CatalogService catalogService;

    @PostMapping("/movies")
    @ResponseStatus(HttpStatus.CREATED)
    public Movie createMovie(@Valid @RequestBody MovieRequest req) {
        return catalogService.createMovie(req);
    }

    @PostMapping("/venues")
    @ResponseStatus(HttpStatus.CREATED)
    public Venue createVenue(@Valid @RequestBody VenueRequest req) {
        return catalogService.createVenue(req);
    }

    @PostMapping("/screens")
    @ResponseStatus(HttpStatus.CREATED)
    public ScreenResponse createScreen(@Valid @RequestBody ScreenRequest req) {
        return catalogService.createScreen(req);
    }

    @PostMapping("/shows")
    @ResponseStatus(HttpStatus.CREATED)
    public ShowResponse createShow(@Valid @RequestBody ShowRequest req) {
        return catalogService.createShow(req);
    }
}
```

### Step 12: Make yourself an admin
Registration always creates `USER` accounts, which is deliberate: a public endpoint must never let someone pick their own role. Promote your account directly in `auth_db`:

```sql
UPDATE users SET role = 'ADMIN' WHERE email = 'rakesh@test.com';
```

Then **log in again**, because the role is baked into the JWT and an old token still says `USER`.

### Step 13: Run and test
Start **Eureka → Auth → Catalog → Gateway** and wait for all of them to appear at `http://localhost:8761`.

`catalog.http` (everything goes through the Gateway on **8080**):

```http
### 1. Login as admin and copy the accessToken
POST http://localhost:8080/api/auth/login
Content-Type: application/json

{ "email": "rakesh@test.com", "password": "password123" }

### 2. Create a movie
POST http://localhost:8080/api/catalog/admin/movies
Authorization: Bearer ADMIN_TOKEN
Content-Type: application/json

{ "title": "Test Movie", "description": "Demo", "language": "Kannada",
  "genre": "Drama", "durationMinutes": 140, "releaseDate": "2026-12-01" }

### 3. Create a venue
POST http://localhost:8080/api/catalog/admin/venues
Authorization: Bearer ADMIN_TOKEN
Content-Type: application/json

{ "name": "PVR Orion", "city": "Bengaluru", "address": "Rajajinagar" }

### 4. Create a screen (10 rows x 12 seats = 120 seats)
POST http://localhost:8080/api/catalog/admin/screens
Authorization: Bearer ADMIN_TOKEN
Content-Type: application/json

{ "venueId": 1, "name": "Screen 1", "rowCount": 10, "seatsPerRow": 12 }

### 5. Create a show (use a future date)
POST http://localhost:8080/api/catalog/admin/shows
Authorization: Bearer ADMIN_TOKEN
Content-Type: application/json

{ "movieId": 1, "screenId": 1, "startTime": "2026-12-20T18:30:00", "price": 250.00 }

### 6. Browse shows (any logged-in user)
GET http://localhost:8080/api/catalog/shows?movieId=1&city=Bengaluru
Authorization: Bearer ADMIN_TOKEN
```

Then test the security:
1. Register a second user (`user2@test.com`) and log in as them.
2. Repeat request 2 with that user's token. Expect **403**.
3. Repeat request 6 with that token. It should work.
4. Send request 2 with **no token**. Expect **401** from the Gateway.
5. Send request 2 straight to `localhost:8082` with the header `X-User-Role: ADMIN` and no token. It succeeds, which shows the gap of services being reachable directly. Locking that down comes with Docker and microservices security.

### Common problems
| Problem | Fix |
|---|---|
| 503 on `/api/catalog/...` | Catalog isn't registered in Eureka yet. Wait about 30 seconds. |
| 403 on admin endpoints with your account | The token is old. Update the role in `auth_db`, then log in again. |
| `Schema-validation: missing column` | Entity and SQL disagree, e.g. `row_count` vs `rowCount`. Check `@Column(name = ...)`. |
| `LazyInitializationException` | A lazy entity was touched outside the `@Transactional` service. Map to a DTO inside the service. |
| 400 on creating a show | `startTime` is in the past (`@Future`), or the format isn't ISO like `2026-12-20T18:30:00`. |
| 409 on creating a show | A show already exists at that time on that screen. |
| Movie JSON has unexpected fields or fails to serialize | Don't add relations to `Movie` or `Venue`; they're returned directly, so they must stay flat. |

---

## What's next

**Seat service** (port 8083, `seat_db`): stores seat status per show and holds the locking logic. The open question: when a show is created in Catalog, how does Seat learn about it and generate the seats? Start with a simple synchronous approach, then replace it with an event once event-driven architecture has been learned.

After that: **Booking service**, then Payment and Notification, then Docker, Resilience4j, Kafka, tracing, and Config Server as each concept is learned.
