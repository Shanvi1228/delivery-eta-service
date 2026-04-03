# Copilot Codex Build Flow — Live Delivery ETA Engine

> **How to use this file**
> Open VS Code with the `eta-engine/` folder.
> Place `.github/copilot-instructions.md` inside this folder — Copilot reads it automatically.
> Open Copilot Chat (`Ctrl+Shift+I` or `Cmd+Shift+I`).
> Paste each **PROMPT** below into Copilot Chat **one task at a time**, in order.
> Wait for Codex to generate and apply files before moving to the next task.
> Use **Agent Mode** (`@workspace`) for best results — it can create and edit multiple files per prompt.

---

## Pre-Flight: Open Copilot Agent Mode

In VS Code:
1. Press `Ctrl+Shift+P` → `GitHub Copilot: Open Chat`
2. Select **Agent Mode** from the dropdown (the robot icon)
3. Confirm model is set to **GPT-4o / Codex** (top of chat panel)
4. Ensure `.github/copilot-instructions.md` is in your workspace root

---

## TASK 1 — Project Bootstrap

**PROMPT:**
```
Initialize a Spring Boot 3.2 Maven project for the eta-engine.

Create the following files:
1. pom.xml with these dependencies: spring-boot-starter-web, spring-boot-starter-data-jpa, spring-boot-starter-data-redis, spring-boot-starter-websocket, postgresql (runtime), lombok.
   - Java version: 17
   - Group: com.etaengine
   - ArtifactId: eta-engine

2. src/main/java/com/etaengine/EtaEngineApplication.java — main class with @SpringBootApplication and @EnableScheduling.

3. docker-compose.yml — PostgreSQL 15 and Redis 7, ports 5432 and 6379.

4. src/main/resources/application.yml — with datasource pointing to localhost:5432/etadb (user: eta_user, pass: eta_pass), redis at localhost:6379, ddl-auto: create-drop, sql.init.mode: always, server.port: 8080.
   Include custom properties: eta.partner.avg-speed-kmph=25, eta.partner.ttl-seconds=30, eta.partner.search-radius-km=10.

Follow all rules in .github/copilot-instructions.md.
```

**Expected output files:**
- `pom.xml`
- `src/main/java/com/etaengine/EtaEngineApplication.java`
- `docker-compose.yml`
- `src/main/resources/application.yml`

---

## TASK 2 — Domain Models + Seed Data

**PROMPT:**
```
Create the JPA entity classes and seed data for the eta-engine project.

1. src/main/java/com/etaengine/model/Zone.java
   - @Entity, @Table(name="zones")
   - Fields: id (Long @GeneratedValue AUTO), name (String), trafficPenaltyMinutes (int)
   - Lombok: @Data @NoArgsConstructor @AllArgsConstructor @Builder

2. src/main/java/com/etaengine/model/DeliveryPartner.java
   - @Entity, @Table(name="delivery_partners")
   - Fields: id (UUID @GeneratedValue UUID strategy), name (String), isAvailable (Boolean default true)
   - Lombok: @Data @NoArgsConstructor @AllArgsConstructor @Builder

3. src/main/java/com/etaengine/model/Order.java
   - @Entity, @Table(name="orders")
   - Fields: id (UUID), restaurantLat (Double), restaurantLng (Double), customerLat (Double), customerLng (Double), status (OrderStatus enum: PLACED, PREPARING, PICKED_UP, DELIVERED), assignedPartnerId (UUID nullable), prepTimeMinutes (int default 15), createdAt (LocalDateTime @CreationTimestamp), zoneId (Long)
   - Lombok: @Data @NoArgsConstructor @AllArgsConstructor @Builder

4. Create the OrderStatus enum at com.etaengine.model.OrderStatus

5. src/main/resources/data.sql — seed 3 zones (Koramangala penalty=5, Indiranagar penalty=3, Whitefield penalty=8) and 5 delivery partners (Ravi, Suresh, Manoj, Ajay, Priya) with fixed UUIDs as specified in copilot-instructions.md.

Follow all rules in .github/copilot-instructions.md.
```

**Expected output files:**
- `src/main/java/com/etaengine/model/Zone.java`
- `src/main/java/com/etaengine/model/DeliveryPartner.java`
- `src/main/java/com/etaengine/model/Order.java`
- `src/main/java/com/etaengine/model/OrderStatus.java`
- `src/main/resources/data.sql`

---

## TASK 3 — DTOs and Repositories

**PROMPT:**
```
Create the DTOs and Spring Data JPA repositories for the eta-engine project.

DTOs (all with Lombok @Data @NoArgsConstructor @AllArgsConstructor @Builder):

1. src/main/java/com/etaengine/dto/PlaceOrderRequest.java
   Fields: restaurantLat (Double), restaurantLng (Double), customerLat (Double), customerLng (Double), prepTimeMinutes (int), zoneId (Long)

2. src/main/java/com/etaengine/dto/LocationUpdateRequest.java
   Fields: partnerId (UUID), lat (Double), lng (Double)

3. src/main/java/com/etaengine/dto/EtaResponse.java
   Fields: orderId (UUID), partnerId (UUID), etaMinutes (int), orderStatus (OrderStatus), computedAt (LocalDateTime)

Repositories (Spring Data JPA interfaces):

4. src/main/java/com/etaengine/repository/ZoneRepository.java — extends JpaRepository<Zone, Long>

5. src/main/java/com/etaengine/repository/DeliveryPartnerRepository.java — extends JpaRepository<DeliveryPartner, UUID>
   Add method: List<DeliveryPartner> findByIsAvailableTrue()

6. src/main/java/com/etaengine/repository/OrderRepository.java — extends JpaRepository<Order, UUID>
   Add methods:
   - List<Order> findByAssignedPartnerIdAndStatusIn(UUID partnerId, List<OrderStatus> statuses)
   - List<Order> findByStatusIn(List<OrderStatus> statuses)

Follow all rules in .github/copilot-instructions.md.
```

**Expected output files:**
- `src/main/java/com/etaengine/dto/PlaceOrderRequest.java`
- `src/main/java/com/etaengine/dto/LocationUpdateRequest.java`
- `src/main/java/com/etaengine/dto/EtaResponse.java`
- `src/main/java/com/etaengine/repository/ZoneRepository.java`
- `src/main/java/com/etaengine/repository/DeliveryPartnerRepository.java`
- `src/main/java/com/etaengine/repository/OrderRepository.java`

---

## TASK 4 — Redis Configuration + WebSocket Configuration

**PROMPT:**
```
Create the Redis and WebSocket configuration classes for the eta-engine project.

1. src/main/java/com/etaengine/config/RedisConfig.java
   - @Configuration class
   - Bean: RedisTemplate<String, String> — uses StringRedisSerializer for both key and value
   - Bean: RedisConnectionFactory — auto-configured by Spring (no manual factory needed, just document this)
   - Bean: MessageListenerAdapter — wraps a RedisMessageSubscriber bean (to be created later), method name "onMessage"
   - Bean: RedisMessageListenerContainer — registers the MessageListenerAdapter on topic channel "eta.updates"
   - Inject RedisConnectionFactory via constructor
   
2. src/main/java/com/etaengine/config/WebSocketConfig.java
   - @Configuration @EnableWebSocketMessageBroker
   - Implements WebSocketMessageBrokerConfigurer
   - registerStompEndpoints: "/ws" with SockJS fallback, allowed origins "*"
   - configureMessageBroker: simple broker on "/topic", app destination prefix "/app"

Follow all rules in .github/copilot-instructions.md.
```

**Expected output files:**
- `src/main/java/com/etaengine/config/RedisConfig.java`
- `src/main/java/com/etaengine/config/WebSocketConfig.java`

---

## TASK 5 — GeoLocationService (Redis GEO Core)

**PROMPT:**
```
Create GeoLocationService.java at src/main/java/com/etaengine/service/GeoLocationService.java.

This service wraps all Redis GEO operations. Use @Slf4j for logging.
Inject RedisTemplate<String, String> and @Value for ttl-seconds and search-radius-km.

Constant: GEO_KEY = "partner:locations"

Implement these methods:

1. void updatePartnerLocation(UUID partnerId, double lat, double lng)
   - GEOADD to GEO_KEY with member = partnerId.toString()
   - SET "partner:ttl:{partnerId}" to "alive" with EX = ttlSeconds
   - Log: "Updated location for partner {}"

2. boolean isPartnerLocationFresh(UUID partnerId)
   - Check if key "partner:ttl:{partnerId}" EXISTS in Redis
   - Return true if exists, false if stale

3. Optional<Double> getDistanceKm(String memberA, String memberB)
   - Use RedisTemplate.opsForGeo().distance(GEO_KEY, memberA, memberB, Metrics.KILOMETERS)
   - Return empty Optional if either member not found

4. void addRestaurantLocation(UUID orderId, double lat, double lng)
   - GEOADD to GEO_KEY with member = "restaurant:{orderId}"

5. List<UUID> findNearestAvailablePartners(double lat, double lng, double radiusKm)
   - Use RedisGeoCommands.GeoRadiusCommandArgs with INCLUDE_DISTANCE, SORT_ASC, COUNT 5
   - Call opsForGeo().radius(GEO_KEY, new Circle(new Point(lng, lat), new Distance(radiusKm, Metrics.KILOMETERS)), args)
   - Filter out members starting with "restaurant:" 
   - Map remaining to UUID list
   - Return list (may be empty)

6. void cacheEta(UUID orderId, EtaResponse etaResponse, long ttlSeconds)
   - Serialize etaResponse to JSON string using Jackson ObjectMapper
   - SET "eta:{orderId}" with EX = ttlSeconds

7. Optional<EtaResponse> getCachedEta(UUID orderId)
   - GET "eta:{orderId}" from Redis
   - Deserialize JSON to EtaResponse
   - Return empty if not found

Follow all rules in .github/copilot-instructions.md.
```

**Expected output files:**
- `src/main/java/com/etaengine/service/GeoLocationService.java`

---

## TASK 6 — ETA Computation Service

**PROMPT:**
```
Create EtaComputationService.java at src/main/java/com/etaengine/service/EtaComputationService.java.

Inject: GeoLocationService, ZoneRepository, OrderRepository. Use @Slf4j.
Inject @Value for avg-speed-kmph (default 25.0).

Implement:

1. EtaResponse computeEta(Order order)
   - Guard: if order.assignedPartnerId is null, throw IllegalStateException("No partner assigned to order")
   - Get distance via geoLocationService.getDistanceKm(order.assignedPartnerId.toString(), "restaurant:" + order.id)
   - If distance empty, log warning and return EtaResponse with etaMinutes = -1 (unknown)
   - Calculate travelTimeMinutes = (distanceKm / avgSpeedKmph) * 60.0
   - Calculate prepTimeRemaining:
       if status == PLACED or PREPARING: max(0, order.prepTimeMinutes - minutesSinceCreated)
       if status == PICKED_UP: 0
       if status == DELIVERED: 0
   - minutesSinceCreated = ChronoUnit.MINUTES.between(order.createdAt, LocalDateTime.now())
   - Get trafficPenalty = zoneRepository.findById(order.zoneId).map(z -> z.trafficPenaltyMinutes).orElse(0)
   - total = (int) Math.round(prepTimeRemaining + travelTimeMinutes + trafficPenalty)
   - Build and return EtaResponse with orderId, partnerId, etaMinutes=total, orderStatus, computedAt=now
   - Log: "Computed ETA for order {}: {} minutes (travel={}, prep={}, traffic={})"

Follow all rules in .github/copilot-instructions.md.
```

**Expected output files:**
- `src/main/java/com/etaengine/service/EtaComputationService.java`

---

## TASK 7 — Redis Pub/Sub (Publisher + Subscriber)

**PROMPT:**
```
Create the Redis Pub/Sub components for the eta-engine.

1. src/main/java/com/etaengine/pubsub/RedisMessagePublisher.java
   - @Service, @Slf4j
   - Inject RedisTemplate<String, String> and ObjectMapper
   - Channel constant: "eta.updates"
   - Method: void publishEtaUpdate(EtaResponse etaResponse)
     - Serialize etaResponse to JSON
     - redisTemplate.convertAndSend("eta.updates", jsonString)
     - Log: "Published ETA update for order {}"

2. src/main/java/com/etaengine/pubsub/RedisMessageSubscriber.java
   - @Service, @Slf4j
   - Inject WebSocketPushService (field injection with @Lazy to avoid circular dependency)
   - Inject ObjectMapper
   - Method: void onMessage(String message, byte[] pattern)
     - Deserialize message JSON to EtaResponse
     - Call webSocketPushService.pushEta(etaResponse)
     - Log: "Received ETA update for order {}, pushing to WebSocket"
     - On deserialization error: log error and return

Follow all rules in .github/copilot-instructions.md.
```

**Expected output files:**
- `src/main/java/com/etaengine/pubsub/RedisMessagePublisher.java`
- `src/main/java/com/etaengine/pubsub/RedisMessageSubscriber.java`

---

## TASK 8 — WebSocket Push Service

**PROMPT:**
```
Create WebSocketPushService.java at src/main/java/com/etaengine/service/WebSocketPushService.java.

- @Service, @Slf4j
- Inject SimpMessagingTemplate (Spring auto-configures this with @EnableWebSocketMessageBroker)
- Method: void pushEta(EtaResponse etaResponse)
  - Destination: "/topic/eta/" + etaResponse.getOrderId()
  - Call messagingTemplate.convertAndSend(destination, etaResponse)
  - Log: "Pushed ETA {} minutes to WebSocket topic {}"

Follow all rules in .github/copilot-instructions.md.
```

**Expected output files:**
- `src/main/java/com/etaengine/service/WebSocketPushService.java`

---

## TASK 9 — Partner Assignment Service

**PROMPT:**
```
Create PartnerAssignmentService.java at src/main/java/com/etaengine/service/PartnerAssignmentService.java.

- @Service, @Slf4j, @Transactional
- Inject: GeoLocationService, DeliveryPartnerRepository, OrderRepository, EtaComputationService, GeoLocationService, RedisMessagePublisher

Implement:

1. Optional<UUID> assignNearestPartner(Order order)
   - Call geoLocationService.findNearestAvailablePartners(order.restaurantLat, order.restaurantLng, searchRadiusKm)
   - Inject @Value("${eta.partner.search-radius-km}") double searchRadiusKm
   - Filter candidates: only partners where DeliveryPartner.isAvailable = true AND isPartnerLocationFresh = true
   - Pick first valid candidate
   - Set partner.isAvailable = false, save
   - Set order.assignedPartnerId = partnerId, set order.status = PREPARING, save
   - Log: "Assigned partner {} to order {}"
   - Return Optional.of(partnerId), or Optional.empty() if no partner found

2. void reassignPartner(UUID orderId)
   - Load order by id, if not found log and return
   - Free current partner: set isAvailable = true, save
   - Set order.assignedPartnerId = null, save
   - Call assignNearestPartner(order)
   - If new partner found: recompute ETA, publish to Redis pub/sub
   - If no partner: log warning "No available partner for reassignment of order {}"

Follow all rules in .github/copilot-instructions.md.
```

**Expected output files:**
- `src/main/java/com/etaengine/service/PartnerAssignmentService.java`

---

## TASK 10 — OrderService

**PROMPT:**
```
Create OrderService.java at src/main/java/com/etaengine/service/OrderService.java.

- @Service, @Slf4j, @Transactional
- Inject: OrderRepository, GeoLocationService, PartnerAssignmentService, EtaComputationService, RedisMessagePublisher

Implement:

1. EtaResponse placeOrder(PlaceOrderRequest request)
   - Build and save Order (status=PLACED, createdAt=now)
   - Add restaurant location to Redis GEO: geoLocationService.addRestaurantLocation(order.id, request.restaurantLat, request.restaurantLng)
   - Call partnerAssignmentService.assignNearestPartner(order)
   - If assigned: compute ETA, cache in Redis (TTL 60s), publish to pub/sub
   - If not assigned: return EtaResponse with etaMinutes = -1
   - Return EtaResponse

2. EtaResponse updateOrderStatus(UUID orderId, OrderStatus newStatus)
   - Load order, update status, save
   - If newStatus == DELIVERED: delete Redis cache key "eta:{orderId}", free partner (isAvailable=true), return empty EtaResponse
   - Else: recompute ETA, cache, publish to pub/sub
   - Return EtaResponse
   - Log: "Order {} status updated to {}"

3. EtaResponse getEta(UUID orderId)
   - Try getCachedEta from Redis
   - If present: return cached
   - If not: load order from DB, recompute, cache, return

Follow all rules in .github/copilot-instructions.md.
```

**Expected output files:**
- `src/main/java/com/etaengine/service/OrderService.java`

---

## TASK 11 — Controllers

**PROMPT:**
```
Create the two REST controllers for the eta-engine.

1. src/main/java/com/etaengine/controller/PartnerController.java
   - @RestController @RequestMapping("/api/partners") @Slf4j
   - Inject: GeoLocationService, OrderRepository, EtaComputationService, RedisMessagePublisher

   Endpoint: POST /api/partners/location
   - @RequestBody LocationUpdateRequest request
   - Call geoLocationService.updatePartnerLocation(request.partnerId, request.lat, request.lng)
   - Find all active orders assigned to this partner (status PREPARING or PLACED)
   - For each order: compute ETA, cache in Redis (60s TTL), publish to pub/sub
   - Return ResponseEntity.ok("Location updated. ETAs recomputed for " + count + " orders.")

2. src/main/java/com/etaengine/controller/OrderController.java
   - @RestController @RequestMapping("/api/orders") @Slf4j
   - Inject: OrderService

   Endpoint: POST /api/orders
   - @RequestBody PlaceOrderRequest request
   - Return ResponseEntity.status(201).body(orderService.placeOrder(request))

   Endpoint: PATCH /api/orders/{orderId}/status
   - @PathVariable UUID orderId, @RequestBody Map<String, String> body
   - Parse OrderStatus from body.get("status")
   - Return ResponseEntity.ok(orderService.updateOrderStatus(orderId, newStatus))

   Endpoint: GET /api/orders/{orderId}/eta
   - @PathVariable UUID orderId
   - Return ResponseEntity.ok(orderService.getEta(orderId))

Follow all rules in .github/copilot-instructions.md.
```

**Expected output files:**
- `src/main/java/com/etaengine/controller/PartnerController.java`
- `src/main/java/com/etaengine/controller/OrderController.java`

---

## TASK 12 — Stale Partner Scheduler

**PROMPT:**
```
Create StalePartnerScheduler.java at src/main/java/com/etaengine/scheduler/StalePartnerScheduler.java.

- @Component, @Slf4j
- Inject: OrderRepository, GeoLocationService, PartnerAssignmentService

Method: @Scheduled(fixedDelay = 10000) void checkStalePartners()
- Call orderRepository.findByStatusIn(List.of(PLACED, PREPARING)) to get active orders
- For each order where assignedPartnerId is not null:
  - Check geoLocationService.isPartnerLocationFresh(order.assignedPartnerId)
  - If NOT fresh: log.warn("Partner {} is stale. Triggering reassignment for order {}", partnerId, orderId)
  - Call partnerAssignmentService.reassignPartner(order.id)
- Log at INFO level: "Stale partner check complete. Active orders scanned: {}"

Follow all rules in .github/copilot-instructions.md.
```

**Expected output files:**
- `src/main/java/com/etaengine/scheduler/StalePartnerScheduler.java`

---

## TASK 13 — Partner Movement Simulator Script

**PROMPT:**
```
Create sim/partner_sim.py — a Python script that simulates a delivery partner moving.

Requirements:
- Uses the `requests` library
- Config variables at the top (easy to change):
    BASE_URL = "http://localhost:8080"
    PARTNER_ID = "aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa"   # Ravi
    START_LAT, START_LNG = 12.9300, 77.6100   # near restaurant
    END_LAT, END_LNG = 12.9400, 77.6200       # near customer
    STEPS = 20
    INTERVAL_SECONDS = 3

Logic:
- Linearly interpolate lat/lng from START to END over STEPS steps
- For each step:
    - POST to {BASE_URL}/api/partners/location with JSON {"partnerId": PARTNER_ID, "lat": current_lat, "lng": current_lng}
    - Print: "Step {i}/{STEPS}: lat={lat:.6f} lng={lng:.6f} → status={response.status_code}"
    - Sleep INTERVAL_SECONDS
- After all steps: print "Simulation complete. Partner has reached destination."

Add a __main__ guard and a brief docstring explaining how to run it.
```

**Expected output files:**
- `sim/partner_sim.py`

---

## TASK 14 — Final Wiring Check

**PROMPT:**
```
Review the entire eta-engine project and fix any issues:

1. Verify RedisConfig.java correctly creates the MessageListenerAdapter bean that wraps RedisMessageSubscriber and registers it on channel "eta.updates" via RedisMessageListenerContainer.

2. Verify EtaEngineApplication.java has @EnableScheduling annotation.

3. Verify there are no circular dependency issues — specifically:
   - RedisMessageSubscriber should use @Lazy injection for WebSocketPushService
   - RedisConfig should use @Lazy for RedisMessageSubscriber bean if needed

4. Verify all @Value annotations have correct property paths matching application.yml:
   - eta.partner.avg-speed-kmph
   - eta.partner.ttl-seconds
   - eta.partner.search-radius-km

5. Verify OrderRepository has the correct JPQL or method names for:
   - findByAssignedPartnerIdAndStatusIn
   - findByStatusIn

6. Add a README.md at the project root with:
   - How to start: `docker-compose up -d` then `mvn spring-boot:run`
   - How to test via Postman (list all 4 endpoints with example request bodies)
   - How to run the simulator: `cd sim && python partner_sim.py`
   - How to connect WebSocket client (URL: ws://localhost:8080/ws, subscribe to /topic/eta/{orderId})

Report all files that were changed.
```

**Expected output files:**
- Any files that need fixing
- `README.md`

---

## Postman Test Flow (Manual Verification)

After running `docker-compose up -d` and `mvn spring-boot:run`, verify in this order:

### Step 1 — Register a partner location
```
POST http://localhost:8080/api/partners/location
Body: {"partnerId": "aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa", "lat": 12.9300, "lng": 77.6100}
Expected: 200 OK, "Location updated. ETAs recomputed for 0 orders."
```

### Step 2 — Place an order
```
POST http://localhost:8080/api/orders
Body: {
  "restaurantLat": 12.9305, "restaurantLng": 77.6105,
  "customerLat": 12.9450, "customerLng": 77.6250,
  "prepTimeMinutes": 15, "zoneId": 1
}
Expected: 201 Created, EtaResponse with etaMinutes > 0, status PREPARING
Save the orderId from the response.
```

### Step 3 — Check ETA
```
GET http://localhost:8080/api/orders/{orderId}/eta
Expected: 200 OK, EtaResponse with cached ETA
```

### Step 4 — Run the simulator
```
cd sim
python partner_sim.py
Watch logs: each step should log "Computed ETA for order X: Y minutes"
```

### Step 5 — Update order to PICKED_UP
```
PATCH http://localhost:8080/api/orders/{orderId}/status
Body: {"status": "PICKED_UP"}
Expected: ETA should decrease (no more prep time)
```

### Step 6 — Test stale partner
```
Wait 30 seconds without sending location updates.
Watch Spring Boot logs for: "Partner X is stale. Triggering reassignment for order Y"
```

---

## WebSocket Client Test (Browser Console)

```javascript
// Open browser console at any page, paste this (requires SockJS + STOMP scripts):
// Include in HTML:
// <script src="https://cdn.jsdelivr.net/npm/sockjs-client/dist/sockjs.min.js"></script>
// <script src="https://cdn.jsdelivr.net/npm/stompjs/lib/stomp.min.js"></script>

const sock = new SockJS('http://localhost:8080/ws');
const stomp = Stomp.over(sock);
stomp.connect({}, function(frame) {
    console.log('Connected:', frame);
    stomp.subscribe('/topic/eta/YOUR_ORDER_ID_HERE', function(message) {
        console.log('ETA Update:', JSON.parse(message.body));
    });
});
```

