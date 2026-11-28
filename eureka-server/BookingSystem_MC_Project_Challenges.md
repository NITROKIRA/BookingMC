# BookingSystem_MC --- Project Challenges and Resolutions

> **Scope:** This document consolidates the challenges explicitly
> discussed in the available previous ChatGPT conversations about the
> ticket-booking microservices project, especially the `auth-service`
> setup and debugging. It distinguishes confirmed errors from learning
> topics and warnings. It does not assume that an issue was encountered
> merely because a technology was discussed.

## 1. Project context

  -----------------------------------------------------------------------
  Item                                Details
  ----------------------------------- -----------------------------------
  Project                             `BookingSystem_MC` ---
                                      ticket-booking microservices

  Current service being debugged      `auth-service`

  Auth-service port                   `8081`

  Eureka Server URL                   `http://localhost:8761/eureka/`

  Database                            PostgreSQL `auth_db`

  PostgreSQL version in logs          `18.4`

  Spring Boot version in latest logs  `4.1.2`

  Java runtime in latest logs         `21.0.13`

  Maven version previously reported   `3.9.16`

  ORM                                 Spring Data JPA / Hibernate

  Schema migration tool               Flyway

  Authentication approach             JWT access token + refresh token

  Schema strategy                     Flyway manages schema; Hibernate
                                      uses `ddl-auto: validate`
  -----------------------------------------------------------------------

The project also includes / has covered Eureka service discovery,
OpenFeign inter-service communication, and an API Gateway. The user has
worked through the authentication DTOs, entities, repositories, service
layer, JWT service, and Spring Security configuration.

------------------------------------------------------------------------

## 2. Confirmed challenges and debugging issues

### Challenge 1 --- Environment variables from `.env` were not being loaded

**What happened**

-   The datasource configuration used placeholders such as `${DB_URL}`,
    `${DB_USERNAME}`, and `${DB_PASSWORD}`.
-   Spring Boot did not automatically load the project's `.env` file.
-   PostgreSQL received the literal text `${DB_USERNAME}` as the
    username, causing database authentication to fail.
-   The JDBC URL was also unresolved / missing while the environment
    configuration was incomplete.

**Why it happened**

A `.env` file is not automatically imported by Spring Boot just because
it exists beside `pom.xml`.

**Resolution discussed**

Add the optional `.env` import under the existing `spring:` section in
`application.yml`:

``` yaml
spring:
  config:
    import: optional:file:.env[.properties]
```

Keep the datasource properties under the same `spring:` root:

``` yaml
spring:
  datasource:
    url: ${DB_URL}
    username: ${DB_USERNAME}
    password: ${DB_PASSWORD}
```

Keep `.env` in the `auth-service` project directory, alongside
`pom.xml`:

``` env
DB_URL=jdbc:postgresql://localhost:5432/auth_db
DB_USERNAME=postgres
DB_PASSWORD=your_database_password
JWT_SECRET=your_base64_secret
```

**Status:** The database connection subsequently succeeded. The logs
showed Hikari connecting to `jdbc:postgresql://localhost:5432/auth_db`.

**Important configuration hygiene:** Keep `.env` out of Git by adding it
to `.gitignore`. Never share actual database passwords or JWT secrets in
chat or commit them to the repository.

------------------------------------------------------------------------

### Challenge 2 --- Flyway migration files were not following the naming convention

**What happened**

Flyway detected SQL migration files but skipped them because their names
did not follow Flyway's versioned migration naming convention. The log
reported that migrations were detected but not run, and that no
migrations were found.

One filename discussed was:

``` text
v1_init.sql
```

**Why it happened**

Flyway versioned SQL migrations must follow this structure:

``` text
V<version>__<description>.sql
```

That means: - The version prefix uses uppercase `V`. - There are two
underscores between the version and description. - The file ends in
`.sql`.

**Resolution**

Rename the migration to:

``` text
src/main/resources/db/migration/V1__init.sql
```

**Successful result in later logs**

``` text
Successfully validated 1 migration
Current version of schema "public": << Empty Schema >>
Migrating schema "public" to version "1 - init"
Successfully applied 1 migration to schema "public", now at version v1
```

A subsequent run confirmed:

``` text
Successfully validated 1 migration
Current version of schema "public": 1
Schema "public" is up to date. No migration necessary.
```

**Status:** Resolved. Flyway successfully applied version 1 and later
recognized the schema as up to date.

------------------------------------------------------------------------

### Challenge 3 --- Hibernate validation failed because `refresh_tokens` was missing

**What happened**

Hibernate reported a schema validation error similar to:

``` text
Schema validation: missing table [refresh_tokens]
```

**Why it happened**

The JPA entity expected a `refresh_tokens` table, but the database
schema did not contain it. The migration had not run because the
migration filename was invalid (Challenge 2).

**Resolution**

-   Correct the Flyway migration filename.
-   Ensure the migration SQL creates both the `users` and
    `refresh_tokens` tables expected by the entities.
-   Keep Flyway responsible for schema creation and Hibernate
    responsible for validation.

The discussed refresh-token table included a relationship from
`refresh_tokens.user_id` to `users.id`, with cascading delete behavior
in the SQL migration.

The recommended JPA setting was:

``` yaml
spring:
  jpa:
    hibernate:
      ddl-auto: validate
```

**Status:** Resolved at the schema level. Later logs show Flyway at
schema version 1 and Hibernate successfully initializing the
`EntityManagerFactory`.

------------------------------------------------------------------------

### Challenge 4 --- `RefreshToken` entity did not have a no-argument constructor

**What happened**

Hibernate reported that `RefreshToken` had no default / no-argument
constructor.

**Why it happened**

JPA entities need a no-argument constructor (at least `protected`) so
Hibernate can instantiate them. Lombok's `@Data` does not generate a
no-argument constructor.

**Resolution discussed**

Add Lombok's `@NoArgsConstructor`, for example:

``` java
import lombok.AccessLevel;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Entity
@Table(name = "refresh_tokens")
public class RefreshToken {
    // entity fields
}
```

`@Data` generates getters, setters, `toString`, `equals`, `hashCode`,
and a required-arguments constructor where applicable. It does **not**
guarantee a no-argument constructor.

**Status:** The constructor fix was recommended. Later Hibernate
initialization succeeded, but the conversation history does not
independently confirm the exact final entity source.

------------------------------------------------------------------------

### Challenge 5 --- JWT secret property could not be resolved

**What happened**

The application failed while creating the dependency chain leading to
`JwtService`:

``` text
Could not resolve placeholder 'app.jwt.secret'
```

The JWT service was reading a property similar to:

``` java
@Value("${app.jwt.secret}")
private String secret;
```

**Why it happened**

Spring could not find a property named `app.jwt.secret`. A likely
configuration mistake was that the `app:` block was missing, incorrectly
named, or indented under `spring:`.

**Correct configuration structure**

The `app:` block must be at the root level of `application.yml`, at the
same indentation level as `spring:` and `eureka:`:

``` yaml
app:
  jwt:
    secret: ${JWT_SECRET}
    access-expiration-ms: 900000
    refresh-expiration-ms: 604800000
```

Do not nest it under `spring:` if the Java code requests
`${app.jwt.secret}`.

The `JWT_SECRET` value must also be supplied through the imported `.env`
file or the process environment. The discussed JWT implementation
Base64-decodes the secret and uses an HMAC key; for HS256, use a
sufficiently strong key (at least 256 bits).

**Status:** The unresolved `app.jwt.secret` error was subsequently
cleared: later logs progressed past JWT bean creation and failed instead
while building the security filter chain.

------------------------------------------------------------------------

### Challenge 6 --- Spring Security request matcher did not start with `/`

**What happened --- latest known startup failure**

The latest log shows:

``` text
One of the patterns in [/api/auth/**, actuator/health]
is missing a leading slash.
```

Then:

``` text
java.lang.IllegalArgumentException: pattern must start with a /
```

The stack trace points to:

``` text
SecurityConfig.java:19
```

**Why it happened**

One request matcher was written without a leading slash:

``` java
.requestMatchers("/api/auth/**", "actuator/health")
```

Spring Security requires path patterns to begin with `/`.

**Fix**

``` java
.requestMatchers("/api/auth/**", "/actuator/health")
```

A corresponding authorization section could look like:

``` java
.authorizeHttpRequests(auth -> auth
    .requestMatchers("/api/auth/**", "/actuator/health").permitAll()
    .anyRequest().authenticated()
)
```

Adjust the permitted endpoints to match the actual controller paths and
security policy.

**Status:** Unresolved in the latest available log. This is the
immediate next fix to apply.

------------------------------------------------------------------------

## 3. Warnings observed (not the cause of the latest failure)

### A. Spring Security generated a default password

The log printed:

``` text
Using generated security password: ...
```

It also reported an in-memory user-details manager.

**Meaning:** Spring Boot's default security user configuration is
active. This warning did not cause the `pattern must start with a /`
exception.

**What still needs checking:** Confirm that the intended custom
authentication setup (`UserDetailsService`, `PasswordEncoder`,
`AuthenticationManager`, and JWT filter / filter chain) is wired into
the application, rather than unintentionally relying on Spring Boot's
generated in-memory user.

### B. `spring.jpa.open-in-view` is enabled

The log warned that database queries may occur during view rendering.

**Meaning:** Open Session in View is enabled by default. For a REST API
/ microservice, explicitly disabling it is generally appropriate:

``` yaml
spring:
  jpa:
    open-in-view: false
```

This warning was not responsible for the startup failure.

### C. No JTA platform available

Hibernate logged:

``` text
No JTA platform available
```

This is informational for a typical application using Spring-managed
local database transactions. It was not the startup failure.

------------------------------------------------------------------------

## 4. Configuration and implementation topics covered

These topics were discussed as part of building the project. They are
included for project continuity, but the available conversation history
does not establish that each one caused a runtime error.

### Authentication DTOs

The project uses request/response DTOs such as: - `RegisterRequest` -
`LoginRequest` - `RefreshRequest` - `AuthResponse`

Concepts discussed: - Java records for concise immutable DTOs. -
`@Valid` to trigger validation of request fields annotated with Jakarta
Validation constraints. - The `this(...)` constructor call to delegate
to another constructor. - `@Builder` to create objects using the builder
pattern.

### User and refresh-token model

The project has discussed: - A `Role` enum with `USER` and `ADMIN`. - A
`RefreshToken` entity. - A `ManyToOne` relationship from refresh token
to user. - `FetchType.LAZY` and `optional = false`. -
`@JoinColumn(name = "user_id")`. - Token expiry using an expiry
date/time field. - Unique token storage and database foreign-key
relationships.

### Service-layer behavior

The auth service implementation has included / discussed: - User
registration and login. - Password hashing with `PasswordEncoder` /
BCrypt. - JWT access-token creation. - Refresh-token creation and
persistence. - Transaction boundaries using `@Transactional`. -
Repository use for users and refresh tokens.

### JWT and Spring Security

Topics discussed: - JWT claims and token generation. - Base64 decoding
of the configured signing secret. - HMAC signing keys. - Access-token
and refresh-token expiry configuration. - `SecurityFilterChain` and
`HttpSecurity`. - Request authorization rules. - Custom user-details
loading and authentication integration.

### Microservices communication and routing

The broader project learning path has covered: - Eureka for service
discovery. - OpenFeign for declarative inter-service HTTP calls. - API
Gateway for routing requests to services.

A previous walkthrough also covered compatibility and setup
considerations: - Keep Spring Boot and Spring Cloud dependency versions
compatible. - Add Spring Cloud LoadBalancer when required for Feign
service-name load balancing. - Avoid adding the servlet
`spring-boot-starter-web` to a reactive WebFlux Gateway unless the
architecture specifically calls for it.

**Evidence limitation:** The available project history does not identify
a specific Eureka registration, Feign call, or Gateway routing runtime
failure. These are recorded as implementation topics, not confirmed
defects.

------------------------------------------------------------------------

## 5. Debugging timeline

  -----------------------------------------------------------------------
  Stage                   Symptom                 Outcome
  ----------------------- ----------------------- -----------------------
  1\. Environment         `.env` placeholders     `.env` import and
  configuration           were not resolved;      datasource
                          PostgreSQL received     configuration were
                          `${DB_USERNAME}`        corrected; DB
                          literally and           connection later
                          connection              succeeded
                          configuration failed    

  2\. Flyway setup        Migration SQL files     Renamed migration to
                          were detected but       `V1__init.sql`; Flyway
                          skipped due to invalid  applied version 1
                          naming                  

  3\. Database schema     Hibernate could not     Correct migration
                          find `refresh_tokens`   created the expected
                                                  schema; Hibernate later
                                                  initialized

  4\. JPA entity          `RefreshToken` lacked a `@NoArgsConstructor`
  construction            no-argument constructor was recommended

  5\. JWT configuration   Spring could not        Root-level `app.jwt`
                          resolve                 configuration / secret
                          `app.jwt.secret`        loading was corrected;
                                                  startup progressed
                                                  further

  6\. Security filter     `actuator/health`       **Still unresolved in
  chain                   lacked a leading slash  latest log**; change it
                                                  to `/actuator/health`
  -----------------------------------------------------------------------

------------------------------------------------------------------------

## 6. Latest verified application state

The latest run demonstrates that the following stages complete
successfully:

-   Spring Boot starts its application context.
-   Two JPA repository interfaces are detected.
-   Tomcat initializes on port `8081`.
-   Hikari connects to PostgreSQL `auth_db`.
-   Flyway validates the migration and reports schema version `1` as up
    to date.
-   Hibernate processes the persistence unit.
-   The JPA `EntityManagerFactory` initializes.

The application then shuts down because the `SecurityFilterChain` bean
cannot be created due to the invalid request matcher pattern.

**Therefore, the immediate blocker is `SecurityConfig.java` line 19, not
PostgreSQL, Flyway, or Hibernate.**

------------------------------------------------------------------------

## 7. Recommended next-step checklist

-   [ ] Fix every request matcher in `SecurityConfig` so each path
    starts with `/`.
-   [ ] Re-run `mvn clean compile`.
-   [ ] Re-run `mvn spring-boot:run`.
-   [ ] Check whether the generated in-memory security user warning
    disappears after custom security beans are correctly configured.
-   [ ] Verify that registration and login endpoints are publicly
    accessible as intended.
-   [ ] Verify that protected endpoints reject unauthenticated requests.
-   [ ] Verify JWT access-token validation and refresh-token rotation /
    expiry behavior.
-   [ ] Test the auth service directly before testing it through the API
    Gateway.
-   [ ] Confirm that Eureka registers the auth service at the expected
    address.
-   [ ] Keep Flyway as the schema migration owner and Hibernate
    `ddl-auto: validate`.
-   [ ] Keep secrets in environment variables / an untracked `.env`
    file, never in source control.

------------------------------------------------------------------------

## 8. Important distinction: confirmed vs. not yet confirmed

**Confirmed challenges:** unresolved environment variables, invalid
Flyway migration naming, missing `refresh_tokens` table, JPA no-argument
constructor issue, unresolved JWT property, and the latest invalid
Spring Security request matcher.

**Warnings rather than blockers:** generated default security password,
Open Session in View warning, and the JTA informational message.

**Topics discussed without a confirmed runtime failure in the available
history:** Eureka discovery, OpenFeign communication, API Gateway
routing, DTO design, role modeling, refresh-token relationship mapping,
and transaction concepts.

This document reflects the project details available from prior
conversations; it should not be treated as a complete audit of source
code or logs that were never shared in chat.
