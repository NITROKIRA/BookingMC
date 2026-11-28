This service is the API Gateway, running on port 8080. It's the single entry point for all clients. It routes requests to the right service, validates the JWT, and passes the user's identity to the services behind it.

The flow works like this:

The client sends Authorization: Bearer <token> to the Gateway.
The Gateway verifies the token's signature and expiry, then forwards the request with X-User-Id and X-User-Role headers.
Catalog, Seat, and Booking just read those headers and never touch JWTs themselves.