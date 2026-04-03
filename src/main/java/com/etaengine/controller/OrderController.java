package com.etaengine.controller;

import com.etaengine.dto.EtaResponse;
import com.etaengine.dto.PlaceOrderRequest;
import com.etaengine.model.OrderStatus;
import com.etaengine.service.OrderService;
import java.util.Map;
import java.util.UUID;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Slf4j
@RestController
@RequestMapping("/api/orders")
public class OrderController {

    private final OrderService orderService;

    public OrderController(OrderService orderService) {
        this.orderService = orderService;
    }

    @PostMapping
    public ResponseEntity<EtaResponse> placeOrder(@RequestBody PlaceOrderRequest request) {
        return ResponseEntity.status(201).body(orderService.placeOrder(request));
    }

    @PatchMapping("/{orderId}/status")
    public ResponseEntity<EtaResponse> updateOrderStatus(
            @PathVariable UUID orderId,
            @RequestBody Map<String, String> body) {
        OrderStatus newStatus = OrderStatus.valueOf(body.get("status"));
        return ResponseEntity.ok(orderService.updateOrderStatus(orderId, newStatus));
    }

    @GetMapping("/{orderId}/eta")
    public ResponseEntity<EtaResponse> getEta(@PathVariable UUID orderId) {
        return ResponseEntity.ok(orderService.getEta(orderId));
    }
}
