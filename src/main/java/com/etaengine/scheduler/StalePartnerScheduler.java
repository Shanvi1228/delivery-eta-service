package com.etaengine.scheduler;

import com.etaengine.model.Order;
import com.etaengine.model.OrderStatus;
import com.etaengine.repository.OrderRepository;
import com.etaengine.service.GeoLocationService;
import com.etaengine.service.PartnerAssignmentService;
import java.util.List;
import java.util.UUID;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Slf4j
@Component
public class StalePartnerScheduler {

    private final OrderRepository orderRepository;
    private final GeoLocationService geoLocationService;
    private final PartnerAssignmentService partnerAssignmentService;

    public StalePartnerScheduler(
            OrderRepository orderRepository,
            GeoLocationService geoLocationService,
            PartnerAssignmentService partnerAssignmentService) {
        this.orderRepository = orderRepository;
        this.geoLocationService = geoLocationService;
        this.partnerAssignmentService = partnerAssignmentService;
    }

    @Scheduled(fixedDelay = 10000)
    public void checkStalePartners() {
        List<Order> activeOrders = orderRepository.findByStatusIn(List.of(OrderStatus.PLACED, OrderStatus.PREPARING));

        for (Order order : activeOrders) {
            UUID partnerId = order.getAssignedPartnerId();
            if (partnerId == null) {
                continue;
            }

            boolean fresh = geoLocationService.isPartnerLocationFresh(partnerId);
            if (!fresh) {
                log.warn("Partner {} is stale. Triggering reassignment for order {}", partnerId, order.getId());
                partnerAssignmentService.reassignPartner(order.getId());
            }
        }

        log.info("Stale partner check complete. Active orders scanned: {}", activeOrders.size());
    }
}
