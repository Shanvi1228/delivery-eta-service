# Copilot Workspace Instructions — Live Delivery ETA Engine

## Project Identity

This is a **standalone Spring Boot backend** called `eta-engine`.
It is a self-contained ETA (Estimated Time of Arrival) computation service — modelled after a simplified Swiggy-style delivery system. There is no existing codebase to integrate with. Everything (delivery partners, orders, zones, traffic) is mocked inside this service itself.

**No frontend is needed.** All endpoints are tested via Postman or curl.

***

## Tech Stack — Exact Versions

| Layer | Technology | Version |
|---|---|---|
| Language | Java | 17 |
| Framework | Spring Boot | 3.2.x |
| Build | Maven | 3.9.x |
| Database | PostgreSQL | 15 (Docker) |
| Cache / Geo / Pub-Sub | Redis | 7 (Docker) |
| WebSocket | Spring WebSocket + STOMP | (included in Boot) |
| ORM | Spring Data JPA + Hibernate | (included in Boot) |
| Redis Client | Spring Data Redis (Lettuce) | (included in Boot) |
| Simulation Script | Python | 3.10+ |

**pom.xml must include exactly these starters:**
- `spring-boot-starter-web`
- `spring-boot-starter-data-jpa`
- `spring-boot-starter-data-redis`
- `spring-boot-starter-websocket`
- `postgresql` (runtime)
- `lombok`
- `jackson-databind` (included via web starter)

***

## Base Package

All Java code lives under:
```
com.etaengine
```

***

## Project Directory Layout (Final Expected Structure)

```
eta-engine/
├── .github/
│   └── copilot-instructions.md
├── src/
│   └── main/
│       ├── java/com/etaengine/
│       │   ├── EtaEngineApplication.java
│       │   ├── config/
│       │   │   ├── RedisConfig.java
│       │   │   └── WebSocketConfig.java
│       │   ├── model/
│       │   │   ├── Order.java
│       │   │   ├── DeliveryPartner.java
│       │   │   └── Zone.java
│       │   ├── dto/
│       │   │   ├── PlaceOrderRequest.java
│       │   │   ├── LocationUpdateRequest.java
│       │   │   └── EtaResponse.java
│       │   ├── repository/
│       │   │   ├── OrderRepository.java
│       │   │   ├── DeliveryPartnerRepository.java
│       │   │   └── ZoneRepository.java
│       │   ├── service/
│       │   │   ├── GeoLocationService.java
│       │   │   ├── EtaComputationService.java
│       │   │   ├── OrderService.java
│       │   │   ├── PartnerAssignmentService.java
│       │   │   └── WebSocketPushService.java
│       │   ├── controller/
│       │   │   ├── OrderController.java
│       │   │   └── PartnerController.java
│       │   ├── pubsub/
│       │   │   ├── RedisMessagePublisher.java
│       │   │   └── RedisMessageSubscriber.java
│       │   └── scheduler/
│       │       └── StalePartnerScheduler.java
│       └── resources/
│           ├── application.yml
│           └── data.sql
├── sim/
│   └── partner_sim.py
├── docker-compose.yml
└── pom.xml
```

***

## Domain Models

### `Order.java` — JPA Entity
```
Table: orders
Fields:
  - id (UUID, primary key)
  - restaurantLat (Double)
  - restaurantLng (Double)
  - customerLat (Double)
  - customerLng (Double)
  - status (Enum: PLACED, PREPARING, PICKED_UP, DELIVERED)
  - assignedPartnerId (UUID, nullable)
  - prepTimeMinutes (int, default 15)
  - createdAt (LocalDateTime)
  - zoneId (Long, FK to zones)
```

### `DeliveryPartner.java` — JPA Entity
```
Table: delivery_partners
Fields:
  - id (UUID, primary key)
  - name (String)
  - isAvailable (Boolean, default true)
```

### `Zone.java` — JPA Entity
```
Table: zones
Fields:
  - id (Long, auto-increment)
  - name (String)        -- e.g., "Koramangala", "Indiranagar"
  - trafficPenaltyMinutes (int)  -- extra minutes added to ETA due to traffic
```

***

## Redis Data Patterns

### 1. Partner Location (GEO + TTL)
- Key: `partner:locations` (Redis GEO set)
- Member: `partnerId` (UUID string)
- Each partner location update sets the geo entry AND a separate TTL key:
  - `partner:ttl:{partnerId}` → `SET EX 30` (expires in 30 seconds)
- If TTL key is missing → partner is stale → trigger re-assignment

### 2. ETA Cache (per order)
- Key: `eta:{orderId}` → JSON string of EtaResponse
- TTL: 60 seconds (recomputed on every partner location ping)

### 3. Pub/Sub Channel
- Channel: `eta.updates`
- Publisher: fires after every ETA recomputation
- Subscriber: `RedisMessageSubscriber` → calls `WebSocketPushService`

***

## ETA Computation Formula

```
ETA (minutes) = prepTimeRemaining + travelTime + trafficPenalty

Where:
  prepTimeRemaining = max(0, order.prepTimeMinutes - minutesSinceOrderPlaced)
  travelTime        = (distanceKm / 25.0) * 60      // 25 km/h average speed
  distanceKm        = Redis GEODIST between partnerId and "restaurant:{orderId}"
  trafficPenalty    = zone.trafficPenaltyMinutes
```

- Restaurant location is stored in the same GEO set as key `restaurant:{orderId}` when the order is placed.
- `GEODIST` is called with unit `km`.
- Round final ETA to nearest integer minute.

***

## REST API Endpoints

### PartnerController — `POST /api/partners/location`
Request body: `{ "partnerId": "uuid", "lat": 12.934, "lng": 77.610 }`
- Store in Redis GEO set `partner:locations`
- Refresh TTL key `partner:ttl:{partnerId}` → 30s
- Trigger ETA recomputation for all ACTIVE orders assigned to this partner
- Publish to `eta.updates` channel

### OrderController — `POST /api/orders`
Request body: `{ "restaurantLat": 12.93, "restaurantLng": 77.61, "customerLat": 12.94, "customerLng": 77.62, "prepTimeMinutes": 15, "zoneId": 1 }`
- Save Order to PostgreSQL with status `PLACED`
- Store restaurant coords in Redis GEO: `GEOADD partner:locations restaurantLng restaurantLat "restaurant:{orderId}"`
- Find nearest available partner via `GEORADIUS` (search radius: 10 km)
- Assign partner → update order status to `PREPARING`
- Compute initial ETA → cache in Redis → push via WebSocket
- Return `EtaResponse`

### OrderController — `PATCH /api/orders/{orderId}/status`
Request body: `{ "status": "PICKED_UP" }`
- Update order status in PostgreSQL
- Recompute ETA
- Push via WebSocket

### OrderController — `GET /api/orders/{orderId}/eta`
- Return current ETA from Redis cache (or recompute if cache miss)

***

## WebSocket Configuration

- Endpoint: `/ws` (SockJS compatible)
- Message broker prefix: `/topic`
- Application destination prefix: `/app`
- ETA push destination: `/topic/eta/{orderId}`
- Clients subscribe to `/topic/eta/{orderId}` to receive live ETA updates

***

## Redis Configuration (`RedisConfig.java`)

```java
// Must configure:
// 1. RedisTemplate<String, String> — for GEO, TTL, pub/sub
// 2. RedisMessageListenerContainer — registers RedisMessageSubscriber on channel "eta.updates"
// 3. MessageListenerAdapter — wraps RedisMessageSubscriber
// Host/port from application.yml: spring.data.redis.host / port
```

***

## WebSocket Config (`WebSocketConfig.java`)

```java
// Implement WebSocketMessageBrokerConfigurer
// registerStompEndpoints: "/ws" with SockJS fallback
// configureMessageBroker: enable simple broker on "/topic", set app dest prefix "/app"
```

***

## `StalePartnerScheduler.java`

- `@Scheduled(fixedDelay = 10000)` — runs every 10 seconds
- Iterates all ACTIVE orders (status PLACED or PREPARING)
- For each assigned partner, checks if `partner:ttl:{partnerId}` key exists in Redis
- If key is MISSING → partner is stale → call `PartnerAssignmentService.reassignPartner(orderId)`
- Log a warning: `"Partner {id} is stale. Triggering reassignment for order {orderId}"`

***

## `data.sql` — Seed Data

Insert 3 zones and 5 delivery partners on application startup:

```sql
INSERT INTO zones (name, traffic_penalty_minutes) VALUES
  ('Koramangala', 5),
  ('Indiranagar', 3),
  ('Whitefield', 8);

INSERT INTO delivery_partners (id, name, is_available) VALUES
  ('aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa', 'Ravi', true),
  ('bbbbbbbb-bbbb-bbbb-bbbb-bbbbbbbbbbbb', 'Suresh', true),
  ('cccccccc-cccc-cccc-cccc-cccccccccccc', 'Manoj', true),
  ('dddddddd-dddd-dddd-dddd-dddddddddddd', 'Ajay', true),
  ('eeeeeeee-eeee-eeee-eeee-eeeeeeeeeeee', 'Priya', true);
```

***

## `application.yml`

```yaml
spring:
  datasource:
    url: jdbc:postgresql://localhost:5432/etadb
    username: eta_user
    password: eta_pass
    driver-class-name: org.postgresql.Driver
  jpa:
    hibernate:
      ddl-auto: create-drop
    show-sql: true
    properties:
      hibernate.format_sql: true
  data:
    redis:
      host: localhost
      port: 6379
  sql:
    init:
      mode: always

server:
  port: 8080

eta:
  partner:
    avg-speed-kmph: 25
    ttl-seconds: 30
    search-radius-km: 10
```

***

## `docker-compose.yml`

```yaml
version: '3.8'
services:
  postgres:
    image: postgres:15
    environment:
      POSTGRES_DB: etadb
      POSTGRES_USER: eta_user
      POSTGRES_PASSWORD: eta_pass
    ports:
      - "5432:5432"

  redis:
    image: redis:7
    ports:
      - "6379:6379"
```

***

## `sim/partner_sim.py` — Partner Movement Simulator

```python
# Simulates a delivery partner slowly moving from one lat/lng to another.
# Sends POST /api/partners/location every 3 seconds with updated coordinates.
# Config: PARTNER_ID, START_LAT, START_LNG, END_LAT, END_LNG, STEPS
# Uses requests library. Interpolates coordinates linearly across STEPS.
```

***

## Coding Standards

1. **Use Lombok** — `@Data`, `@Builder`, `@NoArgsConstructor`, `@AllArgsConstructor` on all models and DTOs
2. **Use `@Slf4j`** for all logging — never `System.out.println`
3. **All services are `@Service`**, all controllers are `@RestController`
4. **`@Transactional`** on service methods that write to PostgreSQL
5. **No business logic in controllers** — controllers only parse request, call service, return response
6. **UUIDs as entity IDs** — `@GeneratedValue(strategy = GenerationType.UUID)`
7. **Return `ResponseEntity<T>`** from all controller methods with proper HTTP status codes
8. **`application.yml` values injected via `@Value`** — no hardcoded config values in Java

***

## What NOT to Do

- Do NOT add Spring Security — no auth needed
- Do NOT add a frontend or Thymeleaf
- Do NOT use H2 — PostgreSQL only
- Do NOT use `@Async` for ETA pushes — use Redis Pub/Sub subscriber callback
- Do NOT call external GPS/Maps APIs — all geo is handled by Redis GEO commands
- Do NOT create unit tests in this phase — focus on functional implementation only
- Do NOT use `ObjectMapper` manually — use Spring's auto-configured Jackson

***

## Key Behaviours to Implement Correctly

1. When a partner location is updated → **immediately** recompute ETAs for all their active orders
2. When an order status changes to `PICKED_UP` → ETA = travel time only (no prep time remaining)
3. When an order status changes to `DELIVERED` → stop pushing ETAs, remove from Redis cache
4. When a partner goes stale (TTL expires) → log warning, reassign to next nearest available partner, push updated ETA
5. All ETA pushes go to `/topic/eta/{orderId}` on the WebSocket broker