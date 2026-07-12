# Hotel Booking Platform

A microservices-based hotel booking platform built with **Java 17** and **Spring Boot**. Seven independently deployable services communicate via **Netflix Eureka** service discovery and **OpenFeign** HTTP clients, with centralized configuration, Redis-backed API composition, and Resilience4j circuit breakers.

📄 A print-friendly setup guide covering everything below is also available at [`docs/Hotel-Booking-Platform-Setup-Guide.pdf`](docs/Hotel-Booking-Platform-Setup-Guide.pdf).

## Architecture

```mermaid
flowchart TB
    subgraph Infra["Infrastructure"]
        SR["ServiceRegistry (Eureka)<br/>:8761"]
        CS["ConfigServer<br/>:8888"]
        MySQL[("MySQL")]
        Redis[("Redis")]
        Zipkin["Zipkin<br/>:9411"]
    end

    Client(["Client"]) --> GW["ApiGateway<br/>:8080"]
    GW --> Hotel["Hotel Service<br/>:8001"]
    GW --> User["User Service<br/>:8002"]
    GW --> Rating["Rating Service<br/>:8003"]
    GW --> Agg["Aggregator<br/>:8004"]

    Agg -->|Feign call| Hotel
    Agg -->|Feign call| User
    Agg -->|Feign call| Rating
    Agg --> Redis

    Hotel --> MySQL
    User --> MySQL
    Rating --> MySQL
    User -.->|profile photos| S3[("AWS S3")]

    Hotel -.register/discover.-> SR
    User -.register/discover.-> SR
    Rating -.register/discover.-> SR
    Agg -.register/discover.-> SR
    GW -.register/discover.-> SR

    Hotel -.pull config.-> CS
    User -.pull config.-> CS
    Rating -.pull config.-> CS
    Agg -.pull config.-> CS
    GW -.pull config.-> CS

    Hotel -.traces.-> Zipkin
    User -.traces.-> Zipkin
    Rating -.traces.-> Zipkin
    Agg -.traces.-> Zipkin
    GW -.traces.-> Zipkin
```

Every service registers itself with **Eureka** on startup and pulls its configuration from the **ConfigServer** (backed by a native, classpath config repo — no external git dependency). The **Aggregator** composes data from `Hotel`, `User`, and `Rating` via Feign clients, wraps each call in a **Resilience4j** circuit breaker with a fallback, and caches the composed responses in **Redis**. Requests to the Aggregator's endpoints from Hotel/Rating are cached to reduce duplicate downstream calls.

## Tech stack

| Concern | Technology |
|---|---|
| Language / framework | Java 17, Spring Boot 3.3.x (ApiGateway on 3.5.x) |
| Service discovery | Netflix Eureka (Spring Cloud) |
| Centralized config | Spring Cloud Config Server (native/classpath backend) |
| Inter-service calls | OpenFeign |
| Circuit breaking | Resilience4j |
| Caching | Spring Cache + Redis |
| Persistence | Spring Data JPA + MySQL |
| Object mapping | MapStruct |
| File storage | AWS S3 (user profile photos, via presigned URLs) |
| Observability | Micrometer + Zipkin tracing, Spring Actuator |
| Security | Spring Security (OAuth2 resource server scaffolding — see [Known limitations](#known-limitations)) |
| Testing | JUnit 5, Mockito, Spring `@WebMvcTest` |
| Containerization | Docker, Docker Compose |

## Services

| Service | Responsibility | Port | Key endpoints |
|---|---|---|---|
| `ServiceRegistry` | Eureka discovery server | 8761 | Dashboard at `/` |
| `ConfigServer` | Centralized configuration | 8888 | `/{application}/{profile}` |
| `ApiGateway` | Single entry point, routes to all services | 8080 | Routes below |
| `Hotel` | Hotel CRUD | 8001 | `/hotels` |
| `User` | User + address CRUD, S3 profile photos | 8002 | `/api/v1/users`, `/api/v1/users/{userId}/address` |
| `Rating` | Ratings/reviews CRUD | 8003 | `/api/ratings` |
| `Aggregator` | Composes Hotel + User + Rating data, cached | 8004 | `/api/v1/aggregate/**` |

## Prerequisites

- Java 17 (JDK)
- Maven (or use the bundled `./mvnw` wrapper in each service)
- MySQL 8 and Redis (or Docker, to run them as containers)
- Docker + Docker Compose, if using the one-command setup
- AWS credentials in the environment (only needed for the User service's S3 profile-photo upload feature; everything else works without it)

## Running the app

### Option A — Docker Compose (recommended, one command)

This builds and starts all 7 services plus MySQL, Redis, and Zipkin, wired together on a Docker network:

```bash
docker-compose up --build
```

Once healthy, hit `http://localhost:8080` through the gateway, or any service's own port directly (see table above). First build takes a few minutes since each service compiles inside its own Maven build stage.

To stop everything: `docker-compose down` (add `-v` to also drop the MySQL volume).

### Option B — Run manually with Maven

Start MySQL and Redis first (you can still use `docker-compose up mysql redis zipkin` for just the infra), then start services **in this order** from each service's own directory:

```bash
# 1. Service discovery
cd ServiceRegistry && ./mvnw spring-boot:run

# 2. Centralized config
cd ConfigServer && ./mvnw spring-boot:run

# 3. Domain services (any order, after 1 & 2 are up)
cd Hotel && ./mvnw spring-boot:run
cd User && ./mvnw spring-boot:run
cd Rating && ./mvnw spring-boot:run

# 4. Aggregator (needs the domain services registered in Eureka)
cd Aggregator && ./mvnw spring-boot:run

# 5. Gateway (entry point for clients)
cd ApiGateway && ./mvnw spring-boot:run
```

Each service defaults to the `local` Spring profile (no auth required — see [Known limitations](#known-limitations)).

## Sample requests

Replace `localhost:8001` etc. with `localhost:8080` and the route prefix if going through the gateway.

**Hotel service**
```bash
curl -X POST http://localhost:8001/hotels \
  -H "Content-Type: application/json" \
  -d '{"name":"Taj Palace","location":"Mumbai","about":"A luxury hotel"}'

curl http://localhost:8001/hotels/1
curl http://localhost:8001/hotels
```

**User service**
```bash
curl -X POST http://localhost:8002/api/v1/users \
  -H "Content-Type: application/json" \
  -d '{"name":"Jane Doe","email":"jane@example.com","phone":"9876543210"}'

curl http://localhost:8002/api/v1/users/1

curl -X POST http://localhost:8002/api/v1/users/1/address \
  -H "Content-Type: application/json" \
  -d '{"street":"123 Main St","city":"Mumbai","state":"Maharashtra","country":"India","pincode":"400001"}'
```

**Rating service**
```bash
curl -X POST http://localhost:8003/api/ratings \
  -H "Content-Type: application/json" \
  -d '{"userId":1,"hotelId":1,"rating":5,"feedback":"Excellent stay, would come back!"}'

curl http://localhost:8003/api/ratings/hotel/1
curl http://localhost:8003/api/ratings/user/1
```

**Aggregator (composed views, cached in Redis)**
```bash
curl http://localhost:8004/api/v1/aggregate/users/1/full-profile
curl http://localhost:8004/api/v1/aggregate/hotels/1/with-ratings
curl http://localhost:8004/api/v1/aggregate/users/1/dashboard
```

## Project structure

```
Hotel-master/
├── ServiceRegistry/    # Eureka server
├── ConfigServer/       # Centralized config (native config-repo)
├── ApiGateway/         # Spring Cloud Gateway + routing
├── Hotel/              # Hotel CRUD domain service
├── User/               # User/address CRUD + S3 profile photos
├── Rating/             # Ratings/reviews domain service
├── Aggregator/         # API composition + caching + circuit breakers
├── docker-compose.yml  # Full stack: infra + all 7 services
└── init-db.sql         # Creates hotel_db, user_db, rating_db
```

Each domain service (`Hotel`, `User`, `Rating`) follows the same layered structure:

```
<Service>/src/main/java/com/example/<Service>/
├── Entity/       # JPA entities
├── Repository/   # Spring Data JPA repositories
├── Service/      # Business logic
├── Controller/   # REST endpoints
├── dto/          # Request/response/update DTOs
├── mapper/       # MapStruct entity <-> DTO mappers
├── Exception/    # Custom exceptions + global handler
└── config/       # Spring Security and other beans
```

## Running the tests

```bash
cd <ServiceName> && ./mvnw test
```

`Hotel`, `Rating`, `User`, and `Aggregator` have unit tests covering the service layer (business logic, exception paths) with Mockito, plus an example `@WebMvcTest` controller slice test in `Hotel`.

## Known limitations

- **OAuth2/JWT security is scaffolded but not wired up.** Every service has a `secure` Spring profile with an OAuth2 resource server filter chain, but no issuer-uri/JWK set is configured and no auth server (e.g. Keycloak) is provisioned. The app runs on the `local` profile (permit-all) by default. This is intentionally left as future work rather than a partially-built security layer.
- No API rate limiting or pagination on list endpoints yet.
- `ApiGateway` runs a newer Spring Boot/Cloud version than the other six services; this works today but is worth aligning for consistency.








Here's a full set of resume-ready bullets based on what's actually in this codebase — pick 4-5 depending on space, but don't use fabricated performance numbers (e.g., "reduced latency by 40%") unless you've actually load-tested it, since that's the first thing an interviewer will drill into.

Suggested project header
Hotel Booking Platform — Microservices Architecture (Personal Project)
Java 17 · Spring Boot · Spring Cloud (Eureka, Config Server, Gateway, OpenFeign) · MySQL · Redis · Resilience4j · MapStruct · AWS S3 · Docker · JUnit5/Mockito

Candidate bullet points (pick the strongest 4-5)
Architected a 7-service microservices platform (Hotel, User, Rating, Aggregator, API Gateway, Service Registry, Config Server) in Java 17 and Spring Boot, using Netflix Eureka for service discovery and OpenFeign for inter-service REST communication.
Designed an API composition layer that aggregates data from 3 downstream services per client request, wrapping every cross-service call in a Resilience4j circuit breaker with dedicated fallback methods to isolate failures and prevent cascading downtime.
Implemented Redis-backed response caching across 7 distinct cache regions with configurable TTLs (5–10 min), reducing redundant downstream service calls for frequently-read composed views.
Centralized configuration management for 5 client services using Spring Cloud Config Server, externalizing environment-specific properties (datasource, service discovery, cache, tracing) from application code.
Built RESTful CRUD APIs for hotels, users, and ratings using a layered Controller-Service-Repository architecture, Spring Data JPA with MySQL, MapStruct for entity-DTO mapping, and centralized exception handling via @RestControllerAdvice.
Integrated AWS S3 for file uploads using presigned URLs, offloading binary transfer from the application server for user profile photo uploads.
Wrote 35+ unit and controller-slice tests (JUnit 5, Mockito, Spring @WebMvcTest) across 4 services covering business logic, validation, and exception paths.
Containerized the full platform (7 services + MySQL + Redis + Zipkin) with Docker and multi-stage builds, orchestrated via Docker Compose with health-check-gated startup ordering for one-command local deployment.
Instrumented distributed tracing across all services using Micrometer and Zipkin to trace requests as they cross service boundaries.
ATS keyword list for your Skills section
Include these verbatim somewhere on the resume (skills line or bullets) since ATS does literal keyword matching:
Microservices, REST API, Spring Boot, Spring Cloud, Java, Service Discovery, API Gateway, Circuit Breaker, Distributed Systems, Caching, Redis, MySQL, JPA/Hibernate, AWS S3, Docker, Docker Compose, JUnit, Mockito, Unit Testing, CI/CD-ready, Distributed Tracing, System Design

Two things to be careful about
Don't claim OAuth2/JWT security as "implemented." It's scaffolded (a secure profile exists) but not functional — no auth server is wired up. Either omit a security bullet entirely, or phrase it honestly as "designed for OAuth2 resource server integration" if asked. Claiming it's done and then failing to explain JWT validation flow in an interview is a bigger red flag than not mentioning it.
Verify the "35+ tests" number yourself — count actual test methods across HotelServiceTest, HotelControllerTest, RatingServiceTest, UserServiceImplTest, AddressServiceImplTest, AggregatorServiceTest by running mvn test per service, since I couldn't execute them in this sandbox (JDK 8 only).
If you want a genuinely measurable performance number instead of a vague one, I can help you set up a quick load test (k6 or JMeter) against the Aggregator endpoints with and without Redis caching — that would give you a real, defensible "X% latency reduction" or "Y req/sec" figure to put on the resume instead of an estimate.


