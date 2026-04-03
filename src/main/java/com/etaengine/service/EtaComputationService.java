package com.etaengine.service;

import com.etaengine.dto.EtaResponse;
import com.etaengine.model.Order;
import com.etaengine.model.OrderStatus;
import com.etaengine.repository.OrderRepository;
import com.etaengine.repository.ZoneRepository;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.Optional;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Slf4j
@Service
public class EtaComputationService {

    private final GeoLocationService geoLocationService;
    private final ZoneRepository zoneRepository;
    private final OrderRepository orderRepository;

    @Value("${eta.partner.avg-speed-kmph:25.0}")
    private double avgSpeedKmph;

    public EtaComputationService(
            GeoLocationService geoLocationService,
            ZoneRepository zoneRepository,
            OrderRepository orderRepository) {
        this.geoLocationService = geoLocationService;
        this.zoneRepository = zoneRepository;
        this.orderRepository = orderRepository;
    }

    public EtaResponse computeEta(Order order) {
        Order orderSnapshot = order;
        if (order.getId() != null) {
            orderSnapshot = orderRepository.findById(order.getId()).orElse(order);
        }

        if (orderSnapshot.getAssignedPartnerId() == null) {
            throw new IllegalStateException("No partner assigned to order");
        }

        LocalDateTime computedAt = LocalDateTime.now();
        Optional<Double> distanceKmOptional = geoLocationService.getDistanceKm(
                orderSnapshot.getAssignedPartnerId().toString(),
                "restaurant:" + orderSnapshot.getId());

        if (distanceKmOptional.isEmpty()) {
            log.warn(
                    "Distance unavailable for order {} and partner {}",
                    orderSnapshot.getId(),
                    orderSnapshot.getAssignedPartnerId());
            return EtaResponse.builder()
                    .orderId(orderSnapshot.getId())
                    .partnerId(orderSnapshot.getAssignedPartnerId())
                    .etaMinutes(-1)
                    .orderStatus(orderSnapshot.getStatus())
                    .computedAt(computedAt)
                    .build();
        }

        double distanceKm = distanceKmOptional.get();
        double travelTimeMinutes = (distanceKm / avgSpeedKmph) * 60.0;

        long minutesSinceCreated = orderSnapshot.getCreatedAt() == null
                ? 0
            : ChronoUnit.MINUTES.between(orderSnapshot.getCreatedAt(), computedAt);

        int prepTimeRemaining;
        if (orderSnapshot.getStatus() == OrderStatus.PLACED || orderSnapshot.getStatus() == OrderStatus.PREPARING) {
            prepTimeRemaining = (int) Math.max(0, orderSnapshot.getPrepTimeMinutes() - minutesSinceCreated);
        } else {
            prepTimeRemaining = 0;
        }

        int trafficPenalty = orderSnapshot.getZoneId() == null
                ? 0
            : zoneRepository.findById(orderSnapshot.getZoneId())
                        .map(zone -> zone.getTrafficPenaltyMinutes())
                        .orElse(0);

        int totalEtaMinutes = (int) Math.round(prepTimeRemaining + travelTimeMinutes + trafficPenalty);

        EtaResponse etaResponse = EtaResponse.builder()
            .orderId(orderSnapshot.getId())
            .partnerId(orderSnapshot.getAssignedPartnerId())
                .etaMinutes(totalEtaMinutes)
            .orderStatus(orderSnapshot.getStatus())
                .computedAt(computedAt)
                .build();

        log.info(
                "Computed ETA for order {}: {} minutes (travel={}, prep={}, traffic={})",
            orderSnapshot.getId(),
                totalEtaMinutes,
                travelTimeMinutes,
                prepTimeRemaining,
                trafficPenalty);

        return etaResponse;
    }
}
