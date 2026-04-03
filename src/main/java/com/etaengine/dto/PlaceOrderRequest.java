package com.etaengine.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PlaceOrderRequest {

    private Double restaurantLat;

    private Double restaurantLng;

    private Double customerLat;

    private Double customerLng;

    private int prepTimeMinutes;

    private Long zoneId;
}
