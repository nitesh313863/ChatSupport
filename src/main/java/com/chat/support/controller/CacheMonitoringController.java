package com.chat.support.controller;

import com.chat.support.dto.response.ResponseModel;
import com.chat.support.serviceImp.MessageCacheService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/cache")
@RequiredArgsConstructor
@Slf4j
@Tag(name = "Cache Monitoring", description = "APIs for monitoring cache statistics")
public class CacheMonitoringController {

    private final MessageCacheService messageCacheService;

    @GetMapping("/messages/stats")
    @Operation(summary = "Get message cache statistics", description = "Returns cache hit/miss statistics for all rooms")
    public ResponseModel<Map<String, Object>> getCacheStats() {
        Map<String, Object> stats = new HashMap<>();
        
        var allStats = messageCacheService.getAllStats();
        Map<String, Map<String, Object>> roomStats = new HashMap<>();
        
        long totalHits = 0;
        long totalMisses = 0;
        long totalEvictions = 0;
        
        for (var entry : allStats.entrySet()) {
            String roomId = entry.getKey();
            var cacheStats = entry.getValue();
            
            Map<String, Object> roomStat = new HashMap<>();
            roomStat.put("hits", cacheStats.hits.get());
            roomStat.put("misses", cacheStats.misses.get());
            roomStat.put("evictions", cacheStats.evictions.get());
            roomStat.put("hitRate", String.format("%.2f%%", cacheStats.getHitRate()));
            
            roomStats.put(roomId, roomStat);
            
            totalHits += cacheStats.hits.get();
            totalMisses += cacheStats.misses.get();
            totalEvictions += cacheStats.evictions.get();
        }
        
        stats.put("rooms", roomStats);
        stats.put("summary", Map.of(
                "totalHits", totalHits,
                "totalMisses", totalMisses,
                "totalEvictions", totalEvictions,
                "overallHitRate", String.format("%.2f%%", 
                        totalHits + totalMisses > 0 
                                ? (double) totalHits / (totalHits + totalMisses) * 100 
                                : 0.0)
        ));
        
        return ResponseModel.success("Cache statistics retrieved", stats);
    }

    @GetMapping("/messages/stats/{roomId}")
    @Operation(summary = "Get message cache statistics for a specific room", description = "Returns cache hit/miss statistics for a given room")
    public ResponseModel<Map<String, Object>> getRoomCacheStats(
            @PathVariable Long roomId) {
        
        var stats = messageCacheService.getStats(roomId);
        Map<String, Object> result = new HashMap<>();
        
        if (stats == null) {
            result.put("roomId", roomId);
            result.put("message", "No cache statistics available for this room");
            return ResponseModel.success("No statistics found", result);
        }
        
        result.put("roomId", roomId);
        result.put("hits", stats.hits.get());
        result.put("misses", stats.misses.get());
        result.put("evictions", stats.evictions.get());
        result.put("hitRate", String.format("%.2f%%", stats.getHitRate()));
        
        return ResponseModel.success("Cache statistics retrieved", result);
    }
}
