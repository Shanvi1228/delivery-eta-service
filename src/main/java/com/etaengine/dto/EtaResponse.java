package com.etaengine.dto;

import com.etaengine.model.OrderStatus;
import java.time.LocalDateTime;
import java.util.UUID;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EtaResponse {

    private UUID orderId;

    private UUID partnerId;

    private int etaMinutes;

    private OrderStatus orderStatus;

    private LocalDateTime computedAt;
}
