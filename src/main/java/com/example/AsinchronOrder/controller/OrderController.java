package com.example.AsinchronOrder.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import com.example.AsinchronOrder.dto.OrderRequest;
import com.example.AsinchronOrder.model.Order;
import com.example.AsinchronOrder.service.MetricsService;
import com.example.AsinchronOrder.service.OrderHistoryService;
import com.example.AsinchronOrder.service.OrderProducerService;
import com.example.AsinchronOrder.service.RateLimiterService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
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
import java.util.List;
import java.util.Map;

@Slf4j
@RestController
@RequestMapping("/api/orders")
@RequiredArgsConstructor
public class OrderController {

    private final OrderProducerService producerService;
    private final RateLimiterService rateLimiterService;
    private final MetricsService metricsService;
    private final OrderHistoryService orderHistoryService;

    /**
     * Создание нового заказа (USER, ADMIN, DIRECTOR)
     */
    @PostMapping
    @PreAuthorize("hasAnyRole('USER', 'ADMIN', 'DIRECTOR')")
    public ResponseEntity<Map<String, Object>> createOrder(
            @Valid @RequestBody OrderRequest request,
            Authentication authentication) {

        String username = authentication.getName();
        log.info("📝 Пользователь {} создает заказ: user={}, book={}",
                username, request.getUserId(), request.getBookId());

        // Проверка rate limit
        if (!rateLimiterService.tryAcquire()) {
            metricsService.incrementRateLimitedOrders();
            log.warn("⛔ Rate limit превышен для пользователя {}", username);

            Map<String, Object> response = new HashMap<>();
            response.put("status", "RATE_LIMITED");
            response.put("message", "Превышен лимит запросов. Попробуйте позже.");
            response.put("maxOrdersPerMinute", rateLimiterService.getMaxOrdersPerMinute());

            return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS).body(response);
        }

        // Создание заказа с информацией о создателе
        Order order = Order.createNew(
                request.getUserId(),
                request.getBookId(),
                request.getEmail(),
                request.getPrice(),
                username  // Добавляем username создателя
        );

        if (request.getBookTitle() != null) {
            order.setBookTitle(request.getBookTitle());
        }

        // Сохраняем в историю
        orderHistoryService.saveOrder(order);

        // Отправка в Kafka
        producerService.sendOrder(order);
        metricsService.incrementTotalOrders();

        Map<String, Object> response = new HashMap<>();
        response.put("orderId", order.getOrderId());
        response.put("status", order.getStatus());
        response.put("message", "Заказ принят в обработку");
        response.put("createdBy", username);

        return ResponseEntity.status(HttpStatus.ACCEPTED).body(response);
    }

    /**
     * Получение своих заказов (USER)
     */
    @GetMapping("/my")
    @PreAuthorize("hasAnyRole('USER', 'ADMIN', 'DIRECTOR')")
    public ResponseEntity<List<Order>> getMyOrders(Authentication authentication) {
        String username = authentication.getName();
        log.info("📋 Пользователь {} запрашивает свои заказы", username);

        List<Order> orders = orderHistoryService.getUserOrders(username);
        return ResponseEntity.ok(orders);
    }

    /**
     * Получение всех заказов (ADMIN, DIRECTOR)
     */
    @GetMapping("/all")
    @PreAuthorize("hasAnyRole('ADMIN', 'DIRECTOR')")
    public ResponseEntity<List<Order>> getAllOrders(Authentication authentication) {
        log.info("📋 Администратор {} запрашивает все заказы", authentication.getName());

        List<Order> orders = orderHistoryService.getAllOrders();
        return ResponseEntity.ok(orders);
    }

    /**
     * Получение заказов конкретного пользователя (ADMIN, DIRECTOR)
     */
    @GetMapping("/user/{username}")
    @PreAuthorize("hasAnyRole('ADMIN', 'DIRECTOR')")
    public ResponseEntity<List<Order>> getUserOrders(
            @PathVariable String username,
            Authentication authentication) {

        log.info("📋 Администратор {} запрашивает заказы пользователя {}",
                authentication.getName(), username);

        List<Order> orders = orderHistoryService.getUserOrders(username);
        return ResponseEntity.ok(orders);
    }

    /**
     * Получение конкретного заказа по ID
     */
    @GetMapping("/{orderId}")
    @PreAuthorize("hasAnyRole('USER', 'ADMIN', 'DIRECTOR')")
    public ResponseEntity<Order> getOrderById(
            @PathVariable String orderId,
            Authentication authentication) {

        String username = authentication.getName();
        Order order = orderHistoryService.getOrderById(orderId);

        if (order == null) {
            return ResponseEntity.notFound().build();
        }

        // USER может видеть только свои заказы
        boolean isAdmin = authentication.getAuthorities().stream()
                .anyMatch(auth -> auth.getAuthority().equals("ROLE_ADMIN") ||
                        auth.getAuthority().equals("ROLE_DIRECTOR"));

        if (!isAdmin && !order.getCreatedByUsername().equals(username)) {
            log.warn("⛔ Пользователь {} пытался получить чужой заказ {}", username, orderId);
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }

        return ResponseEntity.ok(order);
    }

    /**
     * Обновление заказа (ADMIN, DIRECTOR)
     */
    @PutMapping("/{orderId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'DIRECTOR')")
    public ResponseEntity<Map<String, Object>> updateOrder(
            @PathVariable String orderId,
            @RequestBody Order updatedOrder,
            Authentication authentication) {

        log.info("✏️ Администратор {} обновляет заказ {}",
                authentication.getName(), orderId);

        Order existingOrder = orderHistoryService.getOrderById(orderId);
        if (existingOrder == null) {
            return ResponseEntity.notFound().build();
        }

        updatedOrder.setOrderId(orderId);
        orderHistoryService.updateOrder(updatedOrder);

        Map<String, Object> response = new HashMap<>();
        response.put("orderId", orderId);
        response.put("message", "Заказ обновлен");
        response.put("updatedBy", authentication.getName());

        return ResponseEntity.ok(response);
    }

    /**
     * Удаление заказа (ADMIN, DIRECTOR)
     */
    @DeleteMapping("/{orderId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'DIRECTOR')")
    public ResponseEntity<Map<String, String>> deleteOrder(
            @PathVariable String orderId,
            Authentication authentication) {

        log.info("🗑️ Администратор {} удаляет заказ {}",
                authentication.getName(), orderId);

        Order order = orderHistoryService.getOrderById(orderId);
        if (order == null) {
            return ResponseEntity.notFound().build();
        }

        orderHistoryService.deleteOrder(orderId);

        Map<String, String> response = new HashMap<>();
        response.put("orderId", orderId);
        response.put("message", "Заказ удален");
        response.put("deletedBy", authentication.getName());

        return ResponseEntity.ok(response);
    }

    /**
     * Получение метрик системы (ADMIN, DIRECTOR)
     */
    @GetMapping("/metrics")
    @PreAuthorize("hasAnyRole('ADMIN', 'DIRECTOR')")
    public ResponseEntity<MetricsService.OrderMetricsSnapshot> getMetrics(Authentication authentication) {
        log.info("📊 Администратор {} запросил метрики", authentication.getName());
        return ResponseEntity.ok(metricsService.getMetricsSnapshot());
    }

    /**
     * Обновление лимитов rate limiter (ADMIN)
     */
    @PutMapping("/rate-limit")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Map<String, Object>> updateRateLimit(
            @RequestParam int ordersPerHour,
            @RequestParam int ordersPerMinute,
            Authentication authentication) {

        log.info("🔧 Администратор {} обновляет rate limits: {}req/hour, {}req/minute",
                authentication.getName(), ordersPerHour, ordersPerMinute);

        rateLimiterService.updateLimits(ordersPerHour, ordersPerMinute);

        Map<String, Object> response = new HashMap<>();
        response.put("maxOrdersPerHour", ordersPerHour);
        response.put("maxOrdersPerMinute", ordersPerMinute);
        response.put("message", "Rate limits обновлены");
        response.put("updatedBy", authentication.getName());

        return ResponseEntity.ok(response);
    }

    /**
     * Сброс счётчика заказов для пользователя (ADMIN, DIRECTOR)
     */
    @DeleteMapping("/user/{userId}/reset")
    @PreAuthorize("hasAnyRole('ADMIN', 'DIRECTOR')")
    public ResponseEntity<Map<String, String>> resetUserOrderCount(
            @PathVariable String userId,
            Authentication authentication) {

        log.info("🔄 Администратор {} сбрасывает счётчик заказов для: {}",
                authentication.getName(), userId);

        rateLimiterService.resetUserCount(userId);

        Map<String, String> response = new HashMap<>();
        response.put("userId", userId);
        response.put("message", "Счётчик заказов сброшен");
        response.put("resetBy", authentication.getName());

        return ResponseEntity.ok(response);
    }

    /**
     * Сброс всех метрик (ADMIN)
     */
    @PostMapping("/metrics/reset")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Map<String, String>> resetMetrics(Authentication authentication) {
        log.info("🔄 Администратор {} сбрасывает метрики", authentication.getName());

        metricsService.reset();

        Map<String, String> response = new HashMap<>();
        response.put("message", "Метрики сброшены");
        response.put("resetBy", authentication.getName());

        return ResponseEntity.ok(response);
    }

    /**
     * Health check - доступен всем
     */
    @GetMapping("/health")
    public ResponseEntity<Map<String, String>> health() {
        Map<String, String> response = new HashMap<>();
        response.put("status", "UP");
        response.put("service", "Order Processing System");
        return ResponseEntity.ok(response);
    }
}