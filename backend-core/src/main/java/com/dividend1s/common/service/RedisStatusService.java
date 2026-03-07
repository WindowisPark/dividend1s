package com.dividend1s.common.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class RedisStatusService {

    private static final String STATUS_KEY_PREFIX = "analysis:status:";
    private static final Duration STATUS_TTL = Duration.ofMinutes(30);

    private final StringRedisTemplate redisTemplate;

    public void updateStatus(UUID analysisId, String status, int progress) {
        String key = STATUS_KEY_PREFIX + analysisId;
        String value = "{\"status\":\"" + status + "\",\"progress\":" + progress + "}";
        redisTemplate.opsForValue().set(key, value, STATUS_TTL);
        log.debug("Analysis status updated in Redis: {} → {}", analysisId, status);
    }

    public String getStatus(UUID analysisId) {
        return redisTemplate.opsForValue().get(STATUS_KEY_PREFIX + analysisId);
    }

    public void deleteStatus(UUID analysisId) {
        redisTemplate.delete(STATUS_KEY_PREFIX + analysisId);
    }
}
