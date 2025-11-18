package com.example.AsinchronOrder.service;

import io.github.resilience4j.retry.annotation.Retry;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import com.example.AsinchronOrder.model.Order;
import com.example.AsinchronOrder.model.OrderStatus;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.KafkaHeaders;
import org.springframework.messaging.Message;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@RequiredArgsConstructor
public class OrderCompletionService {

    private final KafkaTemplate<String, Order> kafkaTemplate;
    private final MetricsService metricsService;

    private static final String COMPLETED_TOPIC = "orders.completed";
    private static final String FAILED_TOPIC = "orders.failed";

    @Retry(name = "orderService", fallbackMethod = "completeOrderFallback")
    public void completeOrder(Order order) {
        try {
            log.info("🎯 Завершение заказа: {}", order.getOrderId());
            order.updateStatus(OrderStatus.COMPLETING);

            // Отправка email с подтверждением
            sendConfirmationEmail(order);

            // Создание цифровой лицензии
            generateDigitalLicense(order);

            // Обновление статистики
            updateOrderStatistics(order);

            order.updateStatus(OrderStatus.COMPLETED);
            metricsService.incrementCompletedOrders();
            
            long processingTime = java.time.Duration.between(
                order.getCreatedAt(), 
                order.getUpdatedAt()
            ).toMillis();
            
            metricsService.recordProcessingTime(processingTime);

            log.info("✅ Заказ успешно завершён: {} (время обработки: {}ms)", 
                    order.getOrderId(), processingTime);

            sendToCompletedTopic(order);

        } catch (Exception e) {
            handleCompletionError(order, e);
        }
    }

    @Retry(name = "orderService")
    private void sendConfirmationEmail(Order order) {
        // Симуляция отправки email
        // В реальной системе здесь был бы вызов email-сервиса
        log.info("📧 Отправка подтверждения на: {} для заказа {}", 
                order.getEmail(), order.getOrderId());
        
        // Симуляция возможной ошибки для демонстрации retry
        if (Math.random() < 0.1) { // 10% вероятность ошибки
            throw new RuntimeException("Email service temporarily unavailable");
        }
    }

    private void generateDigitalLicense(Order order) {
        // Генерация цифровой лицензии для книги
        String licenseKey = java.util.UUID.randomUUID().toString();
        log.info("🔑 Сгенерирован ключ лицензии: {} для заказа {}", 
                licenseKey, order.getOrderId());
    }

    private void updateOrderStatistics(Order order) {
        // Обновление статистики продаж
        log.debug("📊 Обновление статистики для книги: {}", order.getBookId());
    }

    private void sendToCompletedTopic(Order order) {
        Message<Order> message = MessageBuilder
                .withPayload(order)
                .setHeader(KafkaHeaders.TOPIC, COMPLETED_TOPIC)
                .setHeader(KafkaHeaders.KEY, order.getOrderId())
                .build();

        kafkaTemplate.send(message);
    }

    private void handleCompletionError(Order order, Exception e) {
        order.incrementRetryCount();
        
        if (order.getRetryCount() >= 3) {
            order.updateStatus(OrderStatus.FAILED);
            order.setErrorMessage("Completion failed after retries: " + e.getMessage());
            metricsService.incrementFailedOrders();

            log.error("❌ Ошибка завершения заказа после {} попыток: {} - {}", 
                    order.getRetryCount(), order.getOrderId(), e.getMessage());

            Message<Order> message = MessageBuilder
                    .withPayload(order)
                    .setHeader(KafkaHeaders.TOPIC, FAILED_TOPIC)
                    .setHeader(KafkaHeaders.KEY, order.getOrderId())
                    .build();

            kafkaTemplate.send(message);
        } else {
            log.warn("⚠️ Ошибка завершения, попытка {} из 3: {}", 
                    order.getRetryCount(), order.getOrderId());
            throw new RuntimeException(e);
        }
    }

    // Fallback метод для Retry
    public void completeOrderFallback(Order order, Exception e) {
        log.error("❌ Все попытки завершения исчерпаны для заказа: {}", order.getOrderId());
        handleCompletionError(order, e);
    }
}