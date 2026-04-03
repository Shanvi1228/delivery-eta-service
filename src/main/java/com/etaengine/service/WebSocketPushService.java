package com.etaengine.service;

import com.etaengine.dto.EtaResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;

@Slf4j
@Service
public class WebSocketPushService {

    private final SimpMessagingTemplate messagingTemplate;

    public WebSocketPushService(SimpMessagingTemplate messagingTemplate) {
        this.messagingTemplate = messagingTemplate;
    }

    public void pushEta(EtaResponse etaResponse) {
        String destination = "/topic/eta/" + etaResponse.getOrderId();
        messagingTemplate.convertAndSend(destination, etaResponse);
        log.info("Pushed ETA {} minutes to WebSocket topic {}", etaResponse.getEtaMinutes(), destination);
    }
}
