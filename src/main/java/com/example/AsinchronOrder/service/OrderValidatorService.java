package com.example.AsinchronOrder.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import com.example.AsinchronOrder.exception.ValidationException;
import com.example.AsinchronOrder.model.Order;
import com.example.AsinchronOrder.model.OrderStatus;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.KafkaHeaders;
import org.springframework.messaging.Message;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.stereotype.Service;

import java.util.regex.Pattern;

@Slf4j
@Service
@RequiredArgsConstructor
public class OrderValidatorService {

    private final KafkaTemplate<String, Order> kafkaTemplate;
    private final MetricsService metricsService;

    private static final Pattern EMAIL_PATTERN = 
        Pattern.compile("^[A-Za-z0-9+_.-]+@(.+)$");

    private static final String VALIDATED_TOPIC = "orders.validated";
    private static final String FAILED_TOPIC = "orders.failed";

    public void validateOrder(Order order) {
        try {
            log.info("🔍 Валидация заказа: {}", order.getOrderId());
            order.updateStatus(OrderStatus.VALIDATING);

            // Валидация User ID
            if (order.getUserId() == null || order.getUserId().trim().isEmpty()) {
                throw new ValidationException("User ID обязателен");
            }

            // Валидация Book ID
            if (order.getBookId() == null || order.getBookId().trim().isEmpty()) {
                throw new ValidationException("Book ID обязателен");
            }

            // Валидация Email
            if (order.getEmail() == null || !EMAIL_PATTERN.matcher(order.getEmail()).matches()) {
                throw new ValidationException("Некорректный email: " + order.getEmail());
            }

            // Валидация цены
            if (order.getPrice() == null || order.getPrice() <= 0) {
                throw new ValidationException("Цена должна быть больше 0");
            }

            // Валидация пройдена
            order.updateStatus(OrderStatus.VALIDATED);
            metricsService.incrementValidatedOrders();
            
            log.info("✅ Валидация пройдена: {}", order.getOrderId());
            
            // Отправка в следующий топик
            sendToNextStage(order);

        } catch (ValidationException e) {
            handleValidationError(order, e);
        } catch (Exception e) {
            log.error("❌ Неожиданная ошибка валидации: {}", order.getOrderId(), e);
            handleValidationError(order, e);
        }
    }

    private void sendToNextStage(Order order) {
        Message<Order> message = MessageBuilder
                .withPayload(order)
                .setHeader(KafkaHeaders.TOPIC, VALIDATED_TOPIC)
                .setHeader(KafkaHeaders.KEY, order.getOrderId())
                .build();

        kafkaTemplate.send(message);
    }

    private void handleValidationError(Order order, Exception e) {
        order.updateStatus(OrderStatus.FAILED);
        order.setErrorMessage("Validation failed: " + e.getMessage());
        metricsService.incrementFailedOrders();

        log.error("❌ Ошибка валидации: {} - {}", order.getOrderId(), e.getMessage());

        Message<Order> message = MessageBuilder
                .withPayload(order)
                .setHeader(KafkaHeaders.TOPIC, FAILED_TOPIC)
                .setHeader(KafkaHeaders.KEY, order.getOrderId())
                .build();

        kafkaTemplate.send(message);
    }
}