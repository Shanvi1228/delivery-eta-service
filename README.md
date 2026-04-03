# ETA Engine

Live delivery ETA backend built with Spring Boot, PostgreSQL, Redis GEO, and WebSocket push updates.

## Prerequisites

- Java 17
- Maven 3.9+
- Docker Desktop

## Start The System

1. Start infrastructure:

```bash
docker-compose up -d
```

2. Run the Spring Boot app:

```bash
mvn spring-boot:run
```

Server runs at: `http://localhost:8080`

## Postman Test Endpoints

### 1) Update partner location

- Method: `POST`
- URL: `http://localhost:8080/api/partners/location`
- Body (JSON):

```json
{
  "partnerId": "aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa",
  "lat": 12.9300,
  "lng": 77.6100
}
```

### 2) Place order

- Method: `POST`
- URL: `http://localhost:8080/api/orders`
- Body (JSON):

```json
{
  "restaurantLat": 12.9305,
  "restaurantLng": 77.6105,
  "customerLat": 12.9450,
  "customerLng": 77.6250,
  "prepTimeMinutes": 15,
  "zoneId": 1
}
```

### 3) Update order status

- Method: `PATCH`
- URL: `http://localhost:8080/api/orders/{orderId}/status`
- Body (JSON):

```json
{
  "status": "PICKED_UP"
}
```

### 4) Get order ETA

- Method: `GET`
- URL: `http://localhost:8080/api/orders/{orderId}/eta`

## Run Partner Simulator

```bash
cd sim
python partner_sim.py
```

## WebSocket Client Connection

- WebSocket endpoint: `ws://localhost:8080/ws`
- Subscribe topic: `/topic/eta/{orderId}`

Example browser console snippet (SockJS + STOMP):

```javascript
const sock = new SockJS('http://localhost:8080/ws');
const stomp = Stomp.over(sock);

stomp.connect({}, function(frame) {
  console.log('Connected:', frame);
  stomp.subscribe('/topic/eta/YOUR_ORDER_ID_HERE', function(message) {
    console.log('ETA Update:', JSON.parse(message.body));
  });
});
```
