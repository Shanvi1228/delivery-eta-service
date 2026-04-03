package com.etaengine.pubsub;

import com.etaengine.dto.EtaResponse;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

@Slf4j
@Service
public class RedisMessagePublisher {

    public static final String CHANNEL = "eta.updates";

    private final RedisTemplate<String, String> redisTemplate;
    private final ObjectMapper objectMapper;

    public RedisMessagePublisher(RedisTemplate<String, String> redisTemplate, ObjectMapper objectMapper) {
        this.redisTemplate = redisTemplate;
        this.objectMapper = objectMapper;
    }

    public void publishEtaUpdate(EtaResponse etaResponse) {
        try {
            String jsonString = objectMapper.writeValueAsString(etaResponse);
            redisTemplate.convertAndSend(CHANNEL, jsonString);
            log.info("Published ETA update for order {}", etaResponse.getOrderId());
        } catch (JsonProcessingException ex) {
            log.error("Failed to serialize ETA update for order {}", etaResponse.getOrderId(), ex);
        }
    }
}
