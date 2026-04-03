package com.etaengine.service;

import com.etaengine.dto.EtaResponse;
import com.etaengine.model.DeliveryPartner;
import com.etaengine.model.Order;
import com.etaengine.model.OrderStatus;
import com.etaengine.pubsub.RedisMessagePublisher;
import com.etaengine.repository.DeliveryPartnerRepository;
import com.etaengine.repository.OrderRepository;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@Transactional
public class PartnerAssignmentService {

    private final GeoLocationService geoLocationService;
    private final DeliveryPartnerRepository deliveryPartnerRepository;
    private final OrderRepository orderRepository;
    private final EtaComputationService etaComputationService;
    private final RedisMessagePublisher redisMessagePublisher;

    @Value("${eta.partner.search-radius-km}")
    private double searchRadiusKm;

    public PartnerAssignmentService(
            GeoLocationService geoLocationService,
            DeliveryPartnerRepository deliveryPartnerRepository,
            OrderRepository orderRepository,
            EtaComputationService etaComputationService,
            RedisMessagePublisher redisMessagePublisher) {
        this.geoLocationService = geoLocationService;
        this.deliveryPartnerRepository = deliveryPartnerRepository;
        this.orderRepository = orderRepository;
        this.etaComputationService = etaComputationService;
        this.redisMessagePublisher = redisMessagePublisher;
    }

    public Optional<UUID> assignNearestPartner(Order order) {
        if (order.getRestaurantLat() == null || order.getRestaurantLng() == null) {
            log.warn("Order {} is missing restaurant coordinates, cannot assign partner", order.getId());
            return Optional.empty();
        }

        List<UUID> candidatePartnerIds = geoLocationService.findNearestAvailablePartners(
                order.getRestaurantLat(),
                order.getRestaurantLng(),
                searchRadiusKm);

        for (UUID partnerId : candidatePartnerIds) {
            Optional<DeliveryPartner> partnerOptional = deliveryPartnerRepository.findById(partnerId);
            if (partnerOptional.isEmpty()) {
                continue;
            }

            DeliveryPartner partner = partnerOptional.get();
            boolean available = Boolean.TRUE.equals(partner.getIsAvailable());
            boolean fresh = geoLocationService.isPartnerLocationFresh(partnerId);
            if (!available || !fresh) {
                continue;
            }

            partner.setIsAvailable(false);
            deliveryPartnerRepository.save(partner);

            order.setAssignedPartnerId(partnerId);
            order.setStatus(OrderStatus.PREPARING);
            orderRepository.save(order);

            log.info("Assigned partner {} to order {}", partnerId, order.getId());
            return Optional.of(partnerId);
        }

        return Optional.empty();
    }

    public void reassignPartner(UUID orderId) {
        Optional<Order> orderOptional = orderRepository.findById(orderId);
        if (orderOptional.isEmpty()) {
            log.warn("Order {} not found for reassignment", orderId);
            return;
        }

        Order order = orderOptional.get();
        UUID currentPartnerId = order.getAssignedPartnerId();
        if (currentPartnerId != null) {
            deliveryPartnerRepository.findById(currentPartnerId).ifPresent(partner -> {
                partner.setIsAvailable(true);
                deliveryPartnerRepository.save(partner);
            });
        }

        order.setAssignedPartnerId(null);
        orderRepository.save(order);

        Optional<UUID> reassignedPartner = assignNearestPartner(order);
        if (reassignedPartner.isPresent()) {
            EtaResponse etaResponse = etaComputationService.computeEta(order);
            redisMessagePublisher.publishEtaUpdate(etaResponse);
            return;
        }

        log.warn("No available partner for reassignment of order {}", orderId);
    }

    public void markPartnerAvailable(UUID partnerId) {
        if (partnerId == null) {
            return;
        }

        deliveryPartnerRepository.findById(partnerId).ifPresent(partner -> {
            partner.setIsAvailable(true);
            deliveryPartnerRepository.save(partner);
        });
    }
}
