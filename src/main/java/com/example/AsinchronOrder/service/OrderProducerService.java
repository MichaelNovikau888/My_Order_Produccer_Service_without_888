package com.example.AsinchronOrder.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import com.example.AsinchronOrder.model.Order;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.KafkaHeaders;
import org.springframework.kafka.support.SendResult;
import org.springframework.messaging.Message;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.stereotype.Service;

import java.util.concurrent.CompletableFuture;

@Slf4j
@Service
@RequiredArgsConstructor
public class OrderProducerService {

    private final KafkaTemplate<String, Order> kafkaTemplate;

    @Value("${kafka.topics.orders-input}")
    private String ordersInputTopic;

    public void sendOrder(Order order) {
        Message<Order> message = MessageBuilder
                .withPayload(order)
                .setHeader(KafkaHeaders.TOPIC, ordersInputTopic)
                .setHeader(KafkaHeaders.KEY, order.getOrderId())
                .build();

        CompletableFuture<SendResult<String, Order>> future = kafkaTemplate.send(message);

        future.whenComplete((result, ex) -> {
            if (ex == null) {
                log.info("✅ Заказ отправлен в Kafka: {} | Topic: {} | Partition: {} | Offset: {}",
                        order.getOrderId(),
                        result.getRecordMetadata().topic(),
                        result.getRecordMetadata().partition(),
                        result.getRecordMetadata().offset());
            } else {
                log.error("❌ Ошибка отправки заказа в Kafka: {}", order.getOrderId(), ex);
            }
        });
    }
}