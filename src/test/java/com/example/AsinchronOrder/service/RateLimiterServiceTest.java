package com.example.AsinchronOrder.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class RateLimiterServiceTest {

    @Mock
    private RedisTemplate<String, Object> redisTemplate;

    @Mock
    private ValueOperations<String, Object> valueOperations;

    private RateLimiterService rateLimiterService;

    @BeforeEach
    void setUp() {
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        rateLimiterService = new RateLimiterService(redisTemplate);
        
        // Устанавливаем значения через reflection (так как они из @Value)
        ReflectionTestUtils.setField(rateLimiterService, "maxOrdersPerMinute", 2);
        ReflectionTestUtils.setField(rateLimiterService, "enabled", true);
    }

    @Test
    void shouldAllowRequestWhenUnderLimit() {
        // Given
        when(valueOperations.increment(anyString())).thenReturn(1L);

        // When
        boolean result = rateLimiterService.tryAcquire();

        // Then
        assertTrue(result);
        verify(valueOperations).increment(anyString());
    }

    @Test
    void shouldBlockRequestWhenOverLimit() {
        // Given
        when(valueOperations.increment(anyString())).thenReturn(100L);

        // When
        boolean result = rateLimiterService.tryAcquire();

        // Then
        assertFalse(result);
    }

    @Test
    void shouldAllowRequestWhenRateLimiterDisabled() {
        // Given
        ReflectionTestUtils.setField(rateLimiterService, "enabled", false);

        // When
        boolean result = rateLimiterService.tryAcquire();

        // Then
        assertTrue(result);
        verify(valueOperations, never()).increment(anyString());
    }

    @Test
    void shouldCheckUserLimit() {
        // Given
        String userId = "USER001";
        when(valueOperations.increment(anyString())).thenReturn(3L);

        // When
        boolean result = rateLimiterService.checkUserLimit(userId, 5);

        // Then
        assertTrue(result);
    }

    @Test
    void shouldBlockUserWhenLimitExceeded() {
        // Given
        String userId = "USER001";
        when(valueOperations.increment(anyString())).thenReturn(6L);

        // When
        boolean result = rateLimiterService.checkUserLimit(userId, 5);

        // Then
        assertFalse(result);
    }

    @Test
    void shouldResetUserCount() {
        // Given
        String userId = "USER001";
        when(redisTemplate.delete(anyString())).thenReturn(true);

        // When
        rateLimiterService.resetUserCount(userId);

        // Then
        verify(redisTemplate).delete(contains(userId));
    }

    @Test
    void shouldGetUserOrderCount() {
        // Given
        String userId = "USER001";
        when(valueOperations.get(anyString())).thenReturn(3L);

        // When
        Long count = rateLimiterService.getUserOrderCount(userId);

        // Then
        assertEquals(3L, count);
    }

    @Test
    void shouldReturnZeroWhenUserHasNoOrders() {
        // Given
        String userId = "USER001";
        when(valueOperations.get(anyString())).thenReturn(null);

        // When
        Long count = rateLimiterService.getUserOrderCount(userId);

        // Then
        assertEquals(0L, count);
    }
}