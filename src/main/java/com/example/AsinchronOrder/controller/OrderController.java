package com.example.AsinchronOrder.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import com.example.AsinchronOrder.dto.OrderRequest;
import com.example.AsinchronOrder.model.Order;
import com.example.AsinchronOrder.service.MetricsService;
import com.example.AsinchronOrder.service.OrderProducerService;
import com.example.AsinchronOrder.service.RateLimiterService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.HashMap;
import java.util.Map;

@Slf4j
@RestController
@RequestMapping("/api/orders")
@RequiredArgsConstructor
public class OrderController {

    private final OrderProducerService producerService;
    private final RateLimiterService rateLimiterService;
    private final MetricsService metricsService;

    /**
     * Создание нового заказа
     */
    @PostMapping
    public ResponseEntity<Map<String, Object>> createOrder(@Valid @RequestBody OrderRequest request) {
        log.info("📝 Получен запрос на создание заказа: user={}, book={}",
                request.getUserId(), request.getBookId());

        // Проверка rate limit
        if (!rateLimiterService.tryAcquire()) {
            metricsService.incrementRateLimitedOrders();
            log.warn("⛔ Rate limit превышен");

            Map<String, Object> response = new HashMap<>();
            response.put("status", "RATE_LIMITED");
            response.put("message", "Превышен лимит запросов. Попробуйте позже.");
            response.put("maxOrdersPerMinute", rateLimiterService.getMaxOrdersPerMinute());

            return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS).body(response);
        }

        // Создание заказа
        Order order = Order.createNew(
                request.getUserId(),
                request.getBookId(),
                request.getEmail(),
                request.getPrice()
        );

        if (request.getBookTitle() != null) {
            order.setBookTitle(request.getBookTitle());
        }

        // Отправка в Kafka
        producerService.sendOrder(order);
        metricsService.incrementTotalOrders();

        Map<String, Object> response = new HashMap<>();
        response.put("orderId", order.getOrderId());
        response.put("status", order.getStatus());
        response.put("message", "Заказ принят в обработку");

        return ResponseEntity.status(HttpStatus.ACCEPTED).body(response);
    }

    /**
     * Получение метрик системы
     */
    @GetMapping("/metrics")
    public ResponseEntity<MetricsService.OrderMetricsSnapshot> getMetrics() {
        return ResponseEntity.ok(metricsService.getMetricsSnapshot());
    }

    /**
     * Обновление лимитов rate limiter
     */
    @PutMapping("/rate-limit")
    public ResponseEntity<Map<String, Object>> updateRateLimit(
            @RequestParam int ordersPerHour,
            @RequestParam int ordersPerMinute) {

        log.info("🔧 Обновление rate limits: {}req/hour, {}req/minute",
                ordersPerHour, ordersPerMinute);

        rateLimiterService.updateLimits(ordersPerHour, ordersPerMinute);

        Map<String, Object> response = new HashMap<>();
        response.put("maxOrdersPerHour", ordersPerHour);
        response.put("maxOrdersPerMinute", ordersPerMinute);
        response.put("message", "Rate limits обновлены");

        return ResponseEntity.ok(response);
    }

    /**
     * Сброс счётчика заказов для пользователя
     */
    @DeleteMapping("/user/{userId}/reset")
    public ResponseEntity<Map<String, String>> resetUserOrderCount(@PathVariable String userId) {
        log.info("🔄 Сброс счётчика заказов для пользователя: {}", userId);

        rateLimiterService.resetUserCount(userId);

        Map<String, String> response = new HashMap<>();
        response.put("userId", userId);
        response.put("message", "Счётчик заказов сброшен");

        return ResponseEntity.ok(response);
    }

    /**
     * Сброс всех метрик
     */
    @PostMapping("/metrics/reset")
    public ResponseEntity<Map<String, String>> resetMetrics() {
        log.info("🔄 Сброс метрик");

        metricsService.reset();

        Map<String, String> response = new HashMap<>();
        response.put("message", "Метрики сброшены");

        return ResponseEntity.ok(response);
    }

    /**
     * Health check
     */
    @GetMapping("/health")
    public ResponseEntity<Map<String, String>> health() {
        Map<String, String> response = new HashMap<>();
        response.put("status", "UP");
        response.put("service", "Order Processing System");
        return ResponseEntity.ok(response);
    }
}