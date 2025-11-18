package com.example.AsinchronOrder.service;

import com.example.AsinchronOrder.exception.BusinessRuleException;
import com.example.AsinchronOrder.model.Order;
import com.example.AsinchronOrder.model.OrderStatus;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.KafkaHeaders;
import org.springframework.messaging.Message;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@RequiredArgsConstructor
public class BusinessRulesService {

    private final KafkaTemplate<String, Order> kafkaTemplate;
    private final RateLimiterService rateLimiterService;
    private final MetricsService metricsService;

    @Value("${business-rules.max-orders-per-user:5}")
    private int maxOrdersPerUser;

    @Value("${business-rules.high-price-threshold:1000.0}")
    private double highPriceThreshold;

    private static final String PROCESSED_TOPIC = "orders.processed";
    private static final String FAILED_TOPIC = "orders.failed";

    public void applyBusinessRules(Order order) {
        try {
            log.info("📋 Применение бизнес-правил: {}", order.getOrderId());
            order.updateStatus(OrderStatus.APPLYING_RULES);

            // Правило 1: Проверка лимита заказов на пользователя
            if (!rateLimiterService.checkUserLimit(order.getUserId(), maxOrdersPerUser)) {
                throw new BusinessRuleException(
                        String.format("Превышен лимит заказов для пользователя %s (max: %d)",
                                order.getUserId(), maxOrdersPerUser)
                );
            }

            // Правило 2: Дополнительная проверка для дорогих заказов
            if (order.getPrice() > highPriceThreshold) {
                log.warn("⚠️ Высокая сумма заказа: {} ({}€). Требуется дополнительная проверка",
                        order.getOrderId(), order.getPrice());
                performHighValueCheck(order);
            }

            // Правило 3: Проверка на подозрительную активность
            if (isSuspiciousActivity(order)) {
                log.warn("🚨 Подозрительная активность обнаружена для заказа: {}", order.getOrderId());
            }

            // Все правила пройдены
            order.updateStatus(OrderStatus.PROCESSED);
            metricsService.incrementProcessedOrders();

            log.info("✅ Бизнес-правила применены: {}", order.getOrderId());

            sendToNextStage(order);

        } catch (BusinessRuleException e) {
            handleBusinessRuleError(order, e);
        } catch (Exception e) {
            log.error("❌ Неожиданная ошибка бизнес-правил: {}", order.getOrderId(), e);
            handleBusinessRuleError(order, e);
        }
    }

    private void performHighValueCheck(Order order) {
        log.info("🔍 Выполнение дополнительной проверки для заказа: {}", order.getOrderId());
    }

    private boolean isSuspiciousActivity(Order order) {
        Long userOrderCount = rateLimiterService.getUserOrderCount(order.getUserId());
        return userOrderCount != null && userOrderCount > maxOrdersPerUser * 0.8;
    }

    private void sendToNextStage(Order order) {
        Message<Order> message = MessageBuilder
                .withPayload(order)
                .setHeader(KafkaHeaders.TOPIC, PROCESSED_TOPIC)
                .setHeader(KafkaHeaders.KEY, order.getOrderId())
                .build();

        kafkaTemplate.send(message);
    }

    private void handleBusinessRuleError(Order order, Exception e) {
        order.updateStatus(OrderStatus.FAILED);
        order.setErrorMessage("Business rule violation: " + e.getMessage());
        metricsService.incrementFailedOrders();

        log.error("❌ Ошибка бизнес-правил: {} - {}", order.getOrderId(), e.getMessage());

        Message<Order> message = MessageBuilder
                .withPayload(order)
                .setHeader(KafkaHeaders.TOPIC, FAILED_TOPIC)
                .setHeader(KafkaHeaders.KEY, order.getOrderId())
                .build();

        kafkaTemplate.send(message);
    }
}
