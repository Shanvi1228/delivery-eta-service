package com.etaengine.service;

import com.etaengine.dto.EtaResponse;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.geo.Circle;
import org.springframework.data.geo.Distance;
import org.springframework.data.geo.Metrics;
import org.springframework.data.geo.Point;
import org.springframework.data.redis.connection.RedisGeoCommands;
import org.springframework.data.redis.core.GeoOperations;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.stereotype.Service;

@Slf4j
@Service
public class GeoLocationService {

    public static final String GEO_KEY = "partner:locations";

    private final RedisTemplate<String, String> redisTemplate;
    private final ObjectMapper objectMapper;

    @Value("${eta.partner.ttl-seconds}")
    private long ttlSeconds;

    @Value("${eta.partner.search-radius-km}")
    private double searchRadiusKm;

    public GeoLocationService(RedisTemplate<String, String> redisTemplate, ObjectMapper objectMapper) {
        this.redisTemplate = redisTemplate;
        this.objectMapper = objectMapper;
    }

    public void updatePartnerLocation(UUID partnerId, double lat, double lng) {
        GeoOperations<String, String> geoOperations = redisTemplate.opsForGeo();
        geoOperations.add(GEO_KEY, new Point(lng, lat), partnerId.toString());

        ValueOperations<String, String> valueOperations = redisTemplate.opsForValue();
        String ttlKey = "partner:ttl:" + partnerId;
        valueOperations.set(ttlKey, "alive", Duration.ofSeconds(ttlSeconds));

        log.info("Updated location for partner {}", partnerId);
    }

    public boolean isPartnerLocationFresh(UUID partnerId) {
        String ttlKey = "partner:ttl:" + partnerId;
        Boolean exists = redisTemplate.hasKey(ttlKey);
        return Boolean.TRUE.equals(exists);
    }

    public Optional<Double> getDistanceKm(String memberA, String memberB) {
        Distance distance = redisTemplate.opsForGeo().distance(GEO_KEY, memberA, memberB, Metrics.KILOMETERS);
        if (distance == null) {
            return Optional.empty();
        }
        return Optional.of(distance.getValue());
    }

    public void addRestaurantLocation(UUID orderId, double lat, double lng) {
        String restaurantMember = "restaurant:" + orderId;
        redisTemplate.opsForGeo().add(GEO_KEY, new Point(lng, lat), restaurantMember);
    }

    public List<UUID> findNearestAvailablePartners(double lat, double lng, double radiusKm) {
        double effectiveRadiusKm = radiusKm > 0 ? radiusKm : searchRadiusKm;

        RedisGeoCommands.GeoRadiusCommandArgs args = RedisGeoCommands.GeoRadiusCommandArgs
                .newGeoRadiusArgs()
                .includeDistance()
                .sortAscending()
                .limit(5);

        var results = redisTemplate.opsForGeo().radius(
                GEO_KEY,
                new Circle(new Point(lng, lat), new Distance(effectiveRadiusKm, Metrics.KILOMETERS)),
                args);

        List<UUID> partnerIds = new ArrayList<>();
        if (results == null || results.getContent() == null) {
            return partnerIds;
        }

        results.getContent().forEach(result -> {
            String member = result.getContent().getName();
            if (member != null && !member.startsWith("restaurant:")) {
                try {
                    partnerIds.add(UUID.fromString(member));
                } catch (IllegalArgumentException ex) {
                    log.warn("Skipping non-UUID geo member {}", member);
                }
            }
        });

        return partnerIds;
    }

    public void cacheEta(UUID orderId, EtaResponse etaResponse, long ttlSeconds) {
        String key = "eta:" + orderId;
        try {
            String payload = objectMapper.writeValueAsString(etaResponse);
            redisTemplate.opsForValue().set(key, payload, Duration.ofSeconds(ttlSeconds));
        } catch (JsonProcessingException ex) {
            log.error("Failed to serialize ETA response for order {}", orderId, ex);
            throw new IllegalStateException("Failed to cache ETA", ex);
        }
    }

    public Optional<EtaResponse> getCachedEta(UUID orderId) {
        String key = "eta:" + orderId;
        String payload = redisTemplate.opsForValue().get(key);
        if (payload == null) {
            return Optional.empty();
        }

        try {
            return Optional.of(objectMapper.readValue(payload, EtaResponse.class));
        } catch (JsonProcessingException ex) {
            log.error("Failed to deserialize cached ETA for order {}", orderId, ex);
            return Optional.empty();
        }
    }

    public void evictCachedEta(UUID orderId) {
        redisTemplate.delete("eta:" + orderId);
    }
}
