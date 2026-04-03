package com.etaengine.service;

import com.etaengine.dto.EtaResponse;
import com.etaengine.dto.PlaceOrderRequest;
import com.etaengine.model.Order;
import com.etaengine.model.OrderStatus;
import com.etaengine.pubsub.RedisMessagePublisher;
import com.etaengine.repository.OrderRepository;
import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@Transactional
public class OrderService {

    private static final long ETA_CACHE_TTL_SECONDS = 60L;

    private final OrderRepository orderRepository;
    private final GeoLocationService geoLocationService;
    private final PartnerAssignmentService partnerAssignmentService;
    private final EtaComputationService etaComputationService;
    private final RedisMessagePublisher redisMessagePublisher;

    public OrderService(
            OrderRepository orderRepository,
            GeoLocationService geoLocationService,
            PartnerAssignmentService partnerAssignmentService,
            EtaComputationService etaComputationService,
            RedisMessagePublisher redisMessagePublisher) {
        this.orderRepository = orderRepository;
        this.geoLocationService = geoLocationService;
        this.partnerAssignmentService = partnerAssignmentService;
        this.etaComputationService = etaComputationService;
        this.redisMessagePublisher = redisMessagePublisher;
    }

    public EtaResponse placeOrder(PlaceOrderRequest request) {
        Order order = Order.builder()
                .restaurantLat(request.getRestaurantLat())
                .restaurantLng(request.getRestaurantLng())
                .customerLat(request.getCustomerLat())
                .customerLng(request.getCustomerLng())
                .prepTimeMinutes(request.getPrepTimeMinutes())
                .zoneId(request.getZoneId())
                .status(OrderStatus.PLACED)
                .createdAt(LocalDateTime.now())
                .build();

        order = orderRepository.save(order);

        geoLocationService.addRestaurantLocation(order.getId(), request.getRestaurantLat(), request.getRestaurantLng());

        Optional<UUID> assignedPartner = partnerAssignmentService.assignNearestPartner(order);
        if (assignedPartner.isPresent()) {
            Order latestOrder = orderRepository.findById(order.getId()).orElse(order);
            EtaResponse etaResponse = etaComputationService.computeEta(latestOrder);
            geoLocationService.cacheEta(order.getId(), etaResponse, ETA_CACHE_TTL_SECONDS);
            redisMessagePublisher.publishEtaUpdate(etaResponse);
            return etaResponse;
        }

        return EtaResponse.builder()
                .orderId(order.getId())
                .partnerId(null)
                .etaMinutes(-1)
                .orderStatus(order.getStatus())
                .computedAt(LocalDateTime.now())
                .build();
    }

    public EtaResponse updateOrderStatus(UUID orderId, OrderStatus newStatus) {
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new IllegalArgumentException("Order not found: " + orderId));

        order.setStatus(newStatus);

        if (newStatus == OrderStatus.DELIVERED) {
            partnerAssignmentService.markPartnerAvailable(order.getAssignedPartnerId());
            order.setAssignedPartnerId(null);
            orderRepository.save(order);
            geoLocationService.evictCachedEta(orderId);
            log.info("Order {} status updated to {}", orderId, newStatus);
            return EtaResponse.builder().build();
        }

        orderRepository.save(order);
        if (order.getAssignedPartnerId() == null) {
            EtaResponse etaResponse = buildUnassignedEtaResponse(order);
            geoLocationService.cacheEta(orderId, etaResponse, ETA_CACHE_TTL_SECONDS);
            log.info("Order {} status updated to {}", orderId, newStatus);
            return etaResponse;
        }

        EtaResponse etaResponse = etaComputationService.computeEta(order);
        geoLocationService.cacheEta(orderId, etaResponse, ETA_CACHE_TTL_SECONDS);
        redisMessagePublisher.publishEtaUpdate(etaResponse);

        log.info("Order {} status updated to {}", orderId, newStatus);
        return etaResponse;
    }

    public EtaResponse getEta(UUID orderId) {
        Optional<EtaResponse> cachedEta = geoLocationService.getCachedEta(orderId);
        if (cachedEta.isPresent()) {
            return cachedEta.get();
        }

        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new IllegalArgumentException("Order not found: " + orderId));

        if (order.getAssignedPartnerId() == null) {
            EtaResponse etaResponse = buildUnassignedEtaResponse(order);
            geoLocationService.cacheEta(orderId, etaResponse, ETA_CACHE_TTL_SECONDS);
            return etaResponse;
        }

        EtaResponse etaResponse = etaComputationService.computeEta(order);
        geoLocationService.cacheEta(orderId, etaResponse, ETA_CACHE_TTL_SECONDS);
        return etaResponse;
    }

    private EtaResponse buildUnassignedEtaResponse(Order order) {
        return EtaResponse.builder()
                .orderId(order.getId())
                .partnerId(null)
                .etaMinutes(-1)
                .orderStatus(order.getStatus())
                .computedAt(LocalDateTime.now())
                .build();
    }
}
