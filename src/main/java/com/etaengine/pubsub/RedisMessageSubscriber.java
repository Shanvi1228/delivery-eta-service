package com.etaengine.pubsub;

import com.etaengine.dto.EtaResponse;
import com.etaengine.service.WebSocketPushService;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.charset.StandardCharsets;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Lazy;
import org.springframework.data.redis.connection.Message;
import org.springframework.data.redis.connection.MessageListener;
import org.springframework.stereotype.Service;

@Slf4j
@Service
public class RedisMessageSubscriber implements MessageListener {

    @Lazy
    @Autowired
    private WebSocketPushService webSocketPushService;

    private final ObjectMapper objectMapper;

    public RedisMessageSubscriber(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    public void onMessage(String message, @SuppressWarnings("unused") byte[] pattern) {
        try {
            EtaResponse etaResponse = objectMapper.readValue(message, EtaResponse.class);
            webSocketPushService.pushEta(etaResponse);
            log.info("Received ETA update for order {}, pushing to WebSocket", etaResponse.getOrderId());
        } catch (JsonProcessingException ex) {
            log.error("Failed to deserialize ETA update message", ex);
        }
    }

    public void onMessage(String message) {
        onMessage(message, null);
    }

    @Override
    public void onMessage(Message message, byte[] pattern) {
        onMessage(new String(message.getBody(), StandardCharsets.UTF_8), pattern);
    }
}
