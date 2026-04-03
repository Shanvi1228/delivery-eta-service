package com.etaengine.model;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import java.util.UUID;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "orders")
public class Order {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    private Double restaurantLat;

    private Double restaurantLng;

    private Double customerLat;

    private Double customerLng;

    @Enumerated(EnumType.STRING)
    private OrderStatus status;

    private UUID assignedPartnerId;

    @Builder.Default
    private int prepTimeMinutes = 15;

    @CreationTimestamp
    private LocalDateTime createdAt;

    private Long zoneId;
}
