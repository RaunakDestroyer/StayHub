# StayHub Application

A microservices-based hotel booking platform built with **Java 17** and **Spring Boot**. Seven independently deployable services communicate via **Netflix Eureka** service discovery and **OpenFeign** HTTP clients, with centralized configuration, Redis-backed API composition, and Resilience4j circuit breakers.

Every service registers itself with **Eureka** on startup and pulls its configuration from the **ConfigServer** (backed by a native, classpath config repo — no external git dependency). The **Aggregator** composes data from `Hotel`, `User`, and `Rating` via Feign clients, wraps each call in a **Resilience4j** circuit breaker with a fallback, and caches the composed responses in **Redis**. Requests to the Aggregator's endpoints from Hotel/Rating are cached to reduce duplicate downstream calls.

## Architecture

Client → ApiGateway → Hotel Service   → MySQL
                    → User Service    → MySQL, AWS S3
                    → Rating Service  → MySQL
                    → Aggregator      → Redis (cache)
                         ↓ (Feign clients)
                    Hotel + User + Rating

ServiceRegistry (Eureka) ← all services register here
ConfigServer             ← all services pull config from here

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
| Security | Spring Security|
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

`Hotel`, `Rating`, `User`, and `Aggregator` have unit tests covering the service layer (business logic, exception paths) with Mockito, plus an example `@WebMvcTest` controller slice test in `Hotel`.
