package com.etaengine.controller;

import com.etaengine.dto.EtaResponse;
import com.etaengine.dto.LocationUpdateRequest;
import com.etaengine.model.Order;
import com.etaengine.model.OrderStatus;
import com.etaengine.pubsub.RedisMessagePublisher;
import com.etaengine.repository.OrderRepository;
import com.etaengine.service.EtaComputationService;
import com.etaengine.service.GeoLocationService;
import java.util.List;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Slf4j
@RestController
@RequestMapping("/api/partners")
public class PartnerController {

    private static final long ETA_CACHE_TTL_SECONDS = 60L;

    private final GeoLocationService geoLocationService;
    private final OrderRepository orderRepository;
    private final EtaComputationService etaComputationService;
    private final RedisMessagePublisher redisMessagePublisher;

    public PartnerController(
            GeoLocationService geoLocationService,
            OrderRepository orderRepository,
            EtaComputationService etaComputationService,
            RedisMessagePublisher redisMessagePublisher) {
        this.geoLocationService = geoLocationService;
        this.orderRepository = orderRepository;
        this.etaComputationService = etaComputationService;
        this.redisMessagePublisher = redisMessagePublisher;
    }

    @PostMapping("/location")
    public ResponseEntity<String> updateLocation(@RequestBody LocationUpdateRequest request) {
        geoLocationService.updatePartnerLocation(request.getPartnerId(), request.getLat(), request.getLng());

        List<Order> activeOrders = orderRepository.findByAssignedPartnerIdAndStatusIn(
                request.getPartnerId(),
                List.of(OrderStatus.PREPARING, OrderStatus.PLACED));

        int recomputedCount = 0;
        for (Order order : activeOrders) {
            EtaResponse etaResponse = etaComputationService.computeEta(order);
            geoLocationService.cacheEta(order.getId(), etaResponse, ETA_CACHE_TTL_SECONDS);
            redisMessagePublisher.publishEtaUpdate(etaResponse);
            recomputedCount++;
        }

        return ResponseEntity.ok("Location updated. ETAs recomputed for " + recomputedCount + " orders.");
    }
}
