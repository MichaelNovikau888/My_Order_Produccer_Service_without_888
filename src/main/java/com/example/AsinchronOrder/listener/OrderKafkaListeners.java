package com.example.AsinchronOrder.listener;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import com.example.AsinchronOrder.model.Order;
import com.example.AsinchronOrder.service.*;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.Acknowledgment;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class OrderKafkaListeners {

    private final OrderValidatorService validatorService;
    private final OrderEnricherService enricherService;
    private final BusinessRulesService businessRulesService;
    private final OrderCompletionService completionService;

    /**
     * Слушатель входящих заказов - первый этап pipeline
     */
    @KafkaListener(
        topics = "${kafka.topics.orders-input}",
        groupId = "${spring.kafka.consumer.group-id}",
        containerFactory = "kafkaListenerContainerFactory"
    )
    public void handleInputOrder(Order order, Acknowledgment acknowledgment) {
        try {
            log.info("📥 Получен новый заказ: {}", order.getOrderId());
            validatorService.validateOrder(order);
            acknowledgment.acknowledge();
        } catch (Exception e) {
            log.error("❌ Ошибка обработки входящего заказа: {}", order.getOrderId(), e);
            acknowledgment.acknowledge();
        }
    }

    /**
     * Слушатель валидированных заказов - второй этап pipeline
     */
    @KafkaListener(
        topics = "${kafka.topics.orders-validated}",
        groupId = "${spring.kafka.consumer.group-id}",
        containerFactory = "kafkaListenerContainerFactory"
    )
    public void handleValidatedOrder(Order order, Acknowledgment acknowledgment) {
        try {
            log.info("📥 Получен валидированный заказ: {}", order.getOrderId());
            enricherService.enrichOrder(order);
            acknowledgment.acknowledge();
        } catch (Exception e) {
            log.error("❌ Ошибка обработки валидированного заказа: {}", order.getOrderId(), e);
            acknowledgment.acknowledge();
        }
    }

    /**
     * Слушатель обогащённых заказов - третий этап pipeline
     */
    @KafkaListener(
        topics = "${kafka.topics.orders-enriched}",
        groupId = "${spring.kafka.consumer.group-id}",
        containerFactory = "kafkaListenerContainerFactory"
    )
    public void handleEnrichedOrder(Order order, Acknowledgment acknowledgment) {
        try {
            log.info("📥 Получен обогащённый заказ: {}", order.getOrderId());
            businessRulesService.applyBusinessRules(order);
            acknowledgment.acknowledge();
        } catch (Exception e) {
            log.error("❌ Ошибка обработки обогащённого заказа: {}", order.getOrderId(), e);
            acknowledgment.acknowledge();
        }
    }

    /**
     * Слушатель обработанных заказов - четвёртый этап pipeline
     */
    @KafkaListener(
        topics = "${kafka.topics.orders-processed}",
        groupId = "${spring.kafka.consumer.group-id}",
        containerFactory = "kafkaListenerContainerFactory"
    )
    public void handleProcessedOrder(Order order, Acknowledgment acknowledgment) {
        try {
            log.info("📥 Получен обработанный заказ: {}", order.getOrderId());
            completionService.completeOrder(order);
            acknowledgment.acknowledge();
        } catch (Exception e) {
            log.error("❌ Ошибка завершения заказа: {}", order.getOrderId(), e);
            acknowledgment.acknowledge();
        }
    }

    /**
     * Слушатель завершённых заказов - мониторинг
     */
    @KafkaListener(
        topics = "${kafka.topics.orders-completed}",
        groupId = "${spring.kafka.consumer.group-id}",
        containerFactory = "kafkaListenerContainerFactory"
    )
    public void handleCompletedOrder(Order order, Acknowledgment acknowledgment) {
        log.info("✅ Заказ успешно завершён: {} | User: {} | Book: {} | Price: {}€", 
                order.getOrderId(), 
                order.getUserId(), 
                order.getBookId(), 
                order.getPrice());
        acknowledgment.acknowledge();
    }

    /**
     * Слушатель неудачных заказов - мониторинг ошибок
     */
    @KafkaListener(
        topics = "${kafka.topics.orders-failed}",
        groupId = "${spring.kafka.consumer.group-id}",
        containerFactory = "kafkaListenerContainerFactory"
    )
    public void handleFailedOrder(Order order, Acknowledgment acknowledgment) {
        log.error("❌ Заказ завершился с ошибкой: {} | Status: {} | Error: {}", 
                order.getOrderId(), 
                order.getStatus(), 
                order.getErrorMessage());
        acknowledgment.acknowledge();
    }
}