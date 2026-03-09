package com.chat.support.serviceImp;

import com.chat.support.dto.response.ChatListResponseDto;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class ChatListCacheService {

    private static final String CACHE_KEY_PREFIX = "cache:chat:list:user:";
    private static final Duration CHAT_LIST_TTL = Duration.ofSeconds(30);

    private final RedisTemplate<String, String> redisTemplate;
    private final ObjectMapper objectMapper;

    public List<ChatListResponseDto> get(Long userId) {
        try {
            String cached = redisTemplate.opsForValue().get(cacheKey(userId));
            if (cached == null || cached.isBlank()) {
                return null;
            }

            return objectMapper.readValue(
                    cached,
                    new TypeReference<List<ChatListResponseDto>>() {
                    }
            );
        } catch (Exception ex) {
            log.warn("[CHAT-LIST-CACHE] Read failed userId={} error={}",
                    userId, ex.getMessage());
            redisTemplate.delete(cacheKey(userId));
            return null;
        }
    }

    public void put(Long userId, List<ChatListResponseDto> data) {
        try {
            String serialized = objectMapper.writeValueAsString(data);
            redisTemplate.opsForValue().set(
                    cacheKey(userId),
                    serialized,
                    CHAT_LIST_TTL
            );
        } catch (Exception ex) {
            log.warn("[CHAT-LIST-CACHE] Write failed userId={} error={}",
                    userId, ex.getMessage());
        }
    }

    public void evictUser(Long userId) {
        redisTemplate.delete(cacheKey(userId));
    }

    public void evictUsers(Long... userIds) {
        if (userIds == null) {
            return;
        }
        for (Long userId : userIds) {
            if (userId != null) {
                evictUser(userId);
            }
        }
    }

    private String cacheKey(Long userId) {
        return CACHE_KEY_PREFIX + userId;
    }
}
