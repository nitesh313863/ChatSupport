package com.chat.support.serviceImp;

import com.chat.support.dto.response.MessageResponseDto;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;

@Slf4j
@Service
@RequiredArgsConstructor
public class MessageCacheService {

    private final RedisTemplate<String, String> redisTemplate;
    private final ObjectMapper objectMapper;

    @Value("${chat.cache.ttl.minutes:10}")
    private long cacheTtlMinutes;

    @Value("${chat.cache.max-pages-per-room:10}")
    private int maxCachedPagesPerRoom;

    private static final String MESSAGE_CACHE_KEY_PREFIX = "cache:messages:room:";
    private static final String MESSAGE_CACHE_STATS_KEY = "stats:cache:messages";

    // In-memory stats tracking (for monitoring)
    private final Map<String, CacheStats> roomStats = new ConcurrentHashMap<>();

    public static class CacheStats {
        public AtomicLong hits = new AtomicLong(0);
        public AtomicLong misses = new AtomicLong(0);
        public AtomicLong evictions = new AtomicLong(0);

        public double getHitRate() {
            long total = hits.get() + misses.get();
            return total > 0 ? (double) hits.get() / total * 100 : 0.0;
        }
    }

    public String buildCacheKey(Long roomId, int page, int size, String sort) {
        return MESSAGE_CACHE_KEY_PREFIX + roomId + ":page:" + page + ":size:" + size + ":sort:" + sort;
    }

    public List<MessageResponseDto> get(String cacheKey) {
        try {
            String json = redisTemplate.opsForValue().get(cacheKey);
            if (json != null) {
                incrementHit(cacheKey, true);
                log.debug("[MESSAGE-CACHE-HIT] key={}", cacheKey);
                return objectMapper.readValue(json, objectMapper.getTypeFactory()
                        .constructCollectionType(List.class, MessageResponseDto.class));
            }
            incrementHit(cacheKey, false);
            log.debug("[MESSAGE-CACHE-MISS] key={}", cacheKey);
        } catch (JsonProcessingException e) {
            log.error("[MESSAGE-CACHE-ERROR] Failed to deserialize cache key={}", cacheKey, e);
            incrementHit(cacheKey, false);
        } catch (Exception e) {
            log.error("[MESSAGE-CACHE-ERROR] Unexpected error for key={}", cacheKey, e);
        }
        return null;
    }

    public void put(String cacheKey, List<MessageResponseDto> messages) {
        try {
            if (messages == null || messages.isEmpty()) {
                return;
            }
            String json = objectMapper.writeValueAsString(messages);
            redisTemplate.opsForValue().set(cacheKey, json, cacheTtlMinutes, TimeUnit.MINUTES);
            log.debug("[MESSAGE-CACHE-PUT] key={} ttl={}min size={}", cacheKey, cacheTtlMinutes, messages.size());
        } catch (JsonProcessingException e) {
            log.error("[MESSAGE-CACHE-ERROR] Failed to serialize cache key={}", cacheKey, e);
        } catch (Exception e) {
            log.error("[MESSAGE-CACHE-ERROR] Unexpected error for key={}", cacheKey, e);
        }
    }

    public void evictRoom(Long roomId) {
        try {
            String pattern = MESSAGE_CACHE_KEY_PREFIX + roomId + "*";
            redisTemplate.keys(pattern).forEach(key -> {
                redisTemplate.delete(key);
                log.debug("[MESSAGE-CACHE-EVICT] key={}", key);
            });
            
            // Update stats
            roomStats.computeIfPresent(roomId.toString(), (k, stats) -> {
                stats.evictions.incrementAndGet();
                return stats;
            });
            
            log.info("[MESSAGE-CACHE-EVICT] roomId={} cleared", roomId);
        } catch (Exception e) {
            log.error("[MESSAGE-CACHE-EVICT-ERROR] roomId={}", roomId, e);
        }
    }

    public void evictKey(String cacheKey) {
        try {
            redisTemplate.delete(cacheKey);
            log.debug("[MESSAGE-CACHE-EVICT] key={}", cacheKey);
        } catch (Exception e) {
            log.error("[MESSAGE-CACHE-EVICT-ERROR] key={}", cacheKey, e);
        }
    }

    public void evictOldPages(Long roomId, int currentPage) {
        // Evict pages that are too far from current page to save memory
        if (currentPage > maxCachedPagesPerRoom) {
            int pageToEvict = currentPage - maxCachedPagesPerRoom;
            String keyToEvict = buildCacheKey(roomId, pageToEvict, 20, "ASC");
            evictKey(keyToEvict);
        }
    }

    private void incrementHit(String cacheKey, boolean isHit) {
        try {
            // Extract roomId from cacheKey
            String[] parts = cacheKey.split(":");
            if (parts.length >= 4) {
                String roomId = parts[3];
                CacheStats stats = roomStats.computeIfAbsent(roomId, k -> new CacheStats());
                if (isHit) {
                    stats.hits.incrementAndGet();
                } else {
                    stats.misses.incrementAndGet();
                }
            }
        } catch (Exception e) {
            // Ignore stats errors
        }
    }

    public CacheStats getStats(Long roomId) {
        return roomStats.get(roomId.toString());
    }

    public Map<String, CacheStats> getAllStats() {
        return new ConcurrentHashMap<>(roomStats);
    }
}
