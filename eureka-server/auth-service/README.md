## Auth
This is service Auth 
which handles registration, login, and JWT access and refresh tokens. It runs on port 8081 and uses auth_db.

One design point first: Auth only issues tokens. The API Gateway will validate them for every other service, which is why Auth needs no JWT filter.

## Flyway Migration
Flyway Migration is a database version control tool that manages changes to your database schema over time.

Think of it as Git for your database structure.

Whenever you modify your database — create a table, add a column, change a constraint, or insert initial data — Flyway tracks and executes those changes in a controlled sequence.

suppose your ticket-booking application uses PostgreSQL. Initially, you have a users table. Later, you need to add a refresh_tokens table.

Instead of manually creating tables in PostgreSQL, Flyway executes SQL migration files when your application starts.

## DTO
These four files are DTOs (Data Transfer Objects) used in your Spring Boot Authentication Service.

Their main purpose is to transfer data between the client (frontend/Postman) and your backend without directly exposing your database entities.

Since you are building a Ticket Booking Microservices project, these DTOs handle the registration, login, token refresh, and authentication response processes.

## record
A Java record is a concise way to create an immutable data carrier.

## Jwt Service
The JwtService class is responsible for creating and validating JWT (JSON Web Tokens) in your Ticket Booking Authentication Service.

In simple terms, whenever a user logs in successfully, this service generates a token that proves the user's identity. Other microservices can use that token to identify and authorize the user without asking them to log in again.

## Claims
Claims are pieces of information stored inside a JWT about a user or the token itself.

For example, suppose a user logs in with:
- Email: rakesh@gmail.com
- User ID: 101
- Role: USER

## Parse
In simple terms, parse() means reading and interpreting something that was previously created or encoded.
Method	                        What it does
Jwts.parser()	                Creates a JWT parser
verifyWith(key)	                Sets the key used to verify the signature
build()	                        Builds the parser
parseSignedClaims(token)	    Verifies and parses the token
getPayload()	                Returns the claims

## Secret and key
In JWT authentication:
- Secret = The original secret password used to create the cryptographic key.
- Key = The actual cryptographic object used to sign and verify JWT tokens.

## Auth Service
JwtService is responsible for generating and verifying JWTs, AuthService manages the complete authentication workflow:
1. Register a new user.
2. Log in an existing user.
3. Generate access and refresh tokens.
4. Refresh expired access tokens.
5. Log out users.

## Transactional
@Transactional is used in Spring Boot to manage database transactions automatically.

It ensures that a group of database operations either:
1. Completes successfully as a whole (COMMIT).
2. Gets rolled back if an error occurs (ROLLBACK).
   This prevents your database from being left in an inconsistent state.
## auth.http
Think of it as a lightweight alternative to Postman.
auth.http is a simple HTTP request file in IntelliJ IDEA used to send API requests directly to your Spring Boot application without needing Postman or a frontend.
Instead of manually creating a frontend or opening Postman, you can write HTTP requests in auth.http and execute them directly from IntelliJ.