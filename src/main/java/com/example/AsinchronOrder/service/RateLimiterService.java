package com.example.AsinchronOrder.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.concurrent.TimeUnit;

@Slf4j
@Service
@RequiredArgsConstructor
public class RateLimiterService {

    private final RedisTemplate<String, Object> redisTemplate;

    @Value("${rate-limiter.max-orders-per-hour:120}")
    private int maxOrdersPerHour;

    @Value("${rate-limiter.max-orders-per-minute:2}")
    private int maxOrdersPerMinute;

    @Value("${rate-limiter.enabled:true}")
    private boolean enabled;

    private static final String RATE_LIMIT_KEY_PREFIX = "rate_limit:";
    private static final String USER_ORDER_COUNT_PREFIX = "user_orders:";

    /**
     * Проверка лимита запросов в минуту
     */
    public boolean tryAcquire() {
        if (!enabled) {
            return true;
        }

        String key = RATE_LIMIT_KEY_PREFIX + "minute:" + getCurrentMinute();
        Long count = redisTemplate.opsForValue().increment(key);

        if (count == 1) {
            // Устанавливаем TTL на 1 минуту
            redisTemplate.expire(key, Duration.ofMinutes(1));
        }

        boolean allowed = count <= maxOrdersPerMinute;
        
        if (!allowed) {
            log.warn("⛔ Rate limit exceeded: {} requests this minute (max: {})", 
                    count, maxOrdersPerMinute);
        }

        return allowed;
    }

    /**
     * Проверка лимита заказов для конкретного пользователя
     */
    public boolean checkUserLimit(String userId, int maxOrdersPerUser) {
        String key = USER_ORDER_COUNT_PREFIX + userId;
        Long count = redisTemplate.opsForValue().increment(key);

        if (count == 1) {
            // Устанавливаем TTL на 1 час
            redisTemplate.expire(key, Duration.ofHours(1));
        }

        boolean allowed = count <= maxOrdersPerUser;
        
        if (!allowed) {
            log.warn("⛔ User {} exceeded order limit: {} orders (max: {})", 
                    userId, count, maxOrdersPerUser);
        }

        return allowed;
    }

    /**
     * Сброс счётчика для пользователя (для тестирования)
     */
    public void resetUserCount(String userId) {
        String key = USER_ORDER_COUNT_PREFIX + userId;
        redisTemplate.delete(key);
        log.info("🔄 Reset order count for user: {}", userId);
    }

    /**
     * Получить текущее количество заказов пользователя
     */
    public Long getUserOrderCount(String userId) {
        String key = USER_ORDER_COUNT_PREFIX + userId;
        Object value = redisTemplate.opsForValue().get(key);
        return value != null ? Long.parseLong(value.toString()) : 0L;
    }

    /**
     * Обновить лимиты (для динамической настройки)
     */
    public void updateLimits(int newMaxPerHour, int newMaxPerMinute) {
        this.maxOrdersPerHour = newMaxPerHour;
        this.maxOrdersPerMinute = newMaxPerMinute;
        log.info("📊 Rate limits updated: {} per hour, {} per minute", 
                newMaxPerHour, newMaxPerMinute);
    }

    public int getMaxOrdersPerMinute() {
        return maxOrdersPerMinute;
    }

    public int getMaxOrdersPerHour() {
        return maxOrdersPerHour;
    }

    private long getCurrentMinute() {
        return System.currentTimeMillis() / 60000;
    }
}