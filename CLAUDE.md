# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Project Overview

This is a **microservices-based Hotel Booking Platform** built with Java 17 and Spring Boot. It consists of 7 independent Spring Boot services that communicate via Netflix Eureka service discovery and OpenFeign HTTP clients.

## Build & Run Commands

Each service is built and run independently from its own directory:

```bash
# Build a service
cd <ServiceName>
./mvnw clean package

# Run a service
./mvnw spring-boot:run

# Run tests for a service
./mvnw test
```

### Required Infrastructure

- **MySQL** — used by Hotel, User, and Rating services
- **Redis** — used by Aggregator for caching
- **AWS credentials** — used by User service for S3 profile photo uploads (optional)

### Startup Order

Services must start in this order due to dependencies:
1. `ServiceRegistry` (Eureka server, port 8761)
2. `ConfigServer` (centralized config)
3. `Hotel`, `User`, `Rating` (domain services, any order)
4. `Aggregator` (depends on all domain services)
5. `ApiGateway` (entry point for clients)

## Architecture

```
Client → ApiGateway → Hotel Service   → MySQL
                    → User Service    → MySQL, AWS S3
                    → Rating Service  → MySQL
                    → Aggregator      → Redis (cache)
                         ↓ (Feign clients)
                    Hotel + User + Rating

ServiceRegistry (Eureka) ← all services register here
ConfigServer             ← all services pull config from here
```

### Services

| Service | Role | Port |
|---|---|---|
| `ServiceRegistry` | Eureka discovery server | 8761 |
| `ConfigServer` | Centralized configuration | — |
| `ApiGateway` | Routing, OAuth2, load balancing | — |
| `Hotel` | Hotel CRUD (`/hotels`) | — |
| `User` | User/address CRUD, S3 profile photos | — |
| `Rating` | Ratings/reviews CRUD | — |
| `Aggregator` | Composes data from domain services | — |

### Key Patterns

- **API Composition**: `Aggregator` uses OpenFeign to call Hotel, User, and Rating services and merges results. Key endpoints: `GET /api/v1/aggregate/users/{userId}/full-profile`, `GET /api/v1/aggregate/hotels/{hotelId}/with-ratings`.
- **Circuit Breaker**: Resilience4j in Aggregator wraps Feign calls for fault tolerance.
- **Caching**: Spring Cache with Redis in Aggregator.
- **DTO Mapping**: MapStruct is used in all domain services to map between JPA entities and response DTOs. Never return entities directly from controllers.
- **Security**: All services use Spring Security with OAuth2 Resource Server (JWT). ApiGateway acts as OAuth2 client.
- **Observability**: Micrometer + Zipkin tracing is wired in all services.

### Within Each Domain Service

Each of Hotel, User, and Rating follows the same layered structure:
- `Entity/` — JPA entity
- `Repository/` — Spring Data JPA repository
- `Service/` — business logic
- `Controller/` — REST endpoints
- `DTOs/` — request/response objects
- `Config/` — Spring Security and other beans

Configuration is externalized via ConfigServer — no `application.properties` files are committed to each service.
