package com.example.AsinchronOrder.service;

import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import com.example.AsinchronOrder.model.Order;
import com.example.AsinchronOrder.model.OrderStatus;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.KafkaHeaders;
import org.springframework.messaging.Message;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
public class OrderEnricherService {

    private final KafkaTemplate<String, Order> kafkaTemplate;
    private final MetricsService metricsService;

    private static final String ENRICHED_TOPIC = "orders.enriched";
    private static final String FAILED_TOPIC = "orders.failed";

    private final Map<String, Double> discounts = new HashMap<>() {{
        put("VIP", 0.20);      // 20% скидка для VIP
        put("PREMIUM", 0.10);  // 10% скидка для Premium
        put("REGULAR", 0.0);   // Нет скидки для обычных
    }};

    @CircuitBreaker(name = "orderService", fallbackMethod = "enrichOrderFallback")
    public void enrichOrder(Order order) {
        try {
            log.info("💎 Обогащение данных: {}", order.getOrderId());
            order.updateStatus(OrderStatus.ENRICHING);

            // Определение типа пользователя
            String userType = determineUserType(order.getUserId());
            
            // Применение скидки
            Double discount = discounts.getOrDefault(userType, 0.0);
            
            if (discount > 0) {
                order.applyDiscount(discount, userType);
                log.info("🎁 Применена скидка {}% для {} пользователя {}", 
                        discount * 100, userType, order.getUserId());
            } else {
                order.setUserType(userType);
            }

            // Можно добавить дополнительное обогащение
            enrichBookInformation(order);

            order.updateStatus(OrderStatus.ENRICHED);
            metricsService.incrementEnrichedOrders();
            
            log.info("✅ Обогащение завершено: {} (цена: {} -> {})", 
                    order.getOrderId(), order.getOriginalPrice(), order.getPrice());

            sendToNextStage(order);

        } catch (Exception e) {
            handleEnrichmentError(order, e);
        }
    }

    private String determineUserType(String userId) {
        if (userId.toUpperCase().startsWith("VIP")) {
            return "VIP";
        } else if (userId.toUpperCase().startsWith("PREM")) {
            return "PREMIUM";
        }
        return "REGULAR";
    }

    @CircuitBreaker(name = "orderService")
    private void enrichBookInformation(Order order) {
        if (order.getBookTitle() == null || order.getBookTitle().isEmpty()) {
            order.setBookTitle("Digital Book #" + order.getBookId());
        }
        
        log.debug("📚 Информация о книге обновлена: {}", order.getBookTitle());
    }

    private void sendToNextStage(Order order) {
        Message<Order> message = MessageBuilder
                .withPayload(order)
                .setHeader(KafkaHeaders.TOPIC, ENRICHED_TOPIC)
                .setHeader(KafkaHeaders.KEY, order.getOrderId())
                .build();

        kafkaTemplate.send(message);
    }

    private void handleEnrichmentError(Order order, Exception e) {
        order.updateStatus(OrderStatus.FAILED);
        order.setErrorMessage("Enrichment failed: " + e.getMessage());
        metricsService.incrementFailedOrders();

        log.error("❌ Ошибка обогащения: {} - {}", order.getOrderId(), e.getMessage());

        Message<Order> message = MessageBuilder
                .withPayload(order)
                .setHeader(KafkaHeaders.TOPIC, FAILED_TOPIC)
                .setHeader(KafkaHeaders.KEY, order.getOrderId())
                .build();

        kafkaTemplate.send(message);
    }

    // Fallback метод для Circuit Breaker
    public void enrichOrderFallback(Order order, Exception e) {
        log.warn("⚠️ Circuit breaker активирован для заказа: {}", order.getOrderId());
        order.setUserType("REGULAR");
        order.updateStatus(OrderStatus.ENRICHED);
        sendToNextStage(order);
    }
}