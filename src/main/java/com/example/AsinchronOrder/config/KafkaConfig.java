package com.example.AsinchronOrder.config;

import com.example.AsinchronOrder.model.Order;
//import jakarta.annotation.PostConstruct;
//import org.apache.kafka.clients.admin.AdminClient;
import org.apache.kafka.clients.admin.AdminClientConfig;

import org.apache.kafka.clients.admin.NewTopic;
import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.common.serialization.StringSerializer;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.core.DefaultKafkaProducerFactory;
import org.springframework.kafka.core.KafkaAdmin;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.core.ProducerFactory;
import org.springframework.kafka.support.serializer.JsonSerializer;

import java.util.HashMap;
import java.util.Map;


@Configuration
public class KafkaConfig {

    @Value("${spring.kafka.bootstrap-servers}")
    private String bootstrapServers;

    @Value("${kafka.topics.orders-input}")
    private String ordersInputTopic;

    @Value("${kafka.topics.orders-validated}")
    private String ordersValidatedTopic;

    @Value("${kafka.topics.orders-enriched}")
    private String ordersEnrichedTopic;

    @Value("${kafka.topics.orders-processed}")
    private String ordersProcessedTopic;

    @Value("${kafka.topics.orders-completed}")
    private String ordersCompletedTopic;

    @Value("${kafka.topics.orders-failed}")
    private String ordersFailedTopic;

    @Bean
    public KafkaAdmin kafkaAdmin() {
        Map<String, Object> configs = new HashMap<>();
        configs.put(AdminClientConfig.BOOTSTRAP_SERVERS_CONFIG, bootstrapServers);
        return new KafkaAdmin(configs);
    }
//    @PostConstruct
//    public void testKafka() {
//        int retries = 3;
//        for (int i = 0; i < retries; i++) {
//            try {
//                Map<String, Object> configs = new HashMap<>();
//                configs.put(AdminClientConfig.BOOTSTRAP_SERVERS_CONFIG, "localhost:9093");
//                configs.put(AdminClientConfig.REQUEST_TIMEOUT_MS_CONFIG, 30000);  // 30s per try
//                AdminClient admin = AdminClient.create(configs);
//                ListTopicsResult topics = admin.listTopics();
//                topics.names().get(10, TimeUnit.SECONDS);
//                log.info("Kafka подключён на попытке {}: топики OK", i + 1);
//                admin.close();
//                return;  // Успех — выход
//            } catch (Exception e) {
//                log.warn("Kafka connect attempt {} failed: {}", i + 1, e.getMessage());
//                if (i == retries - 1) {
//                    log.error("Kafka error after {} retries: {}", retries, e.getMessage());
//                }
//                try {
//                    Thread.sleep(5000);  // 5s backoff
//                } catch (InterruptedException ie) {
//                    Thread.currentThread().interrupt();
//                }
//            }
//        }
//    }

    @Bean
    public NewTopic ordersInputTopic() {
        return TopicBuilder.name(ordersInputTopic)
                .partitions(3)
                .replicas(1)
                .build();
    }

    @Bean
    public NewTopic ordersValidatedTopic() {
        return TopicBuilder.name(ordersValidatedTopic)
                .partitions(3)
                .replicas(1)
                .build();
    }

    @Bean
    public NewTopic ordersEnrichedTopic() {
        return TopicBuilder.name(ordersEnrichedTopic)
                .partitions(3)
                .replicas(1)
                .build();
    }

    @Bean
    public NewTopic ordersProcessedTopic() {
        return TopicBuilder.name(ordersProcessedTopic)
                .partitions(3)
                .replicas(1)
                .build();
    }

    @Bean
    public NewTopic ordersCompletedTopic() {
        return TopicBuilder.name(ordersCompletedTopic)
                .partitions(3)
                .replicas(1)
                .build();
    }

    @Bean
    public NewTopic ordersFailedTopic() {
        return TopicBuilder.name(ordersFailedTopic)
                .partitions(3)
                .replicas(1)
                .build();
    }
    @Bean
    public ProducerFactory<String, Order> producerFactory() {
        Map<String, Object> configProps = new HashMap<>();
        configProps.put(ProducerConfig.BOOTSTRAP_SERVERS_CONFIG, bootstrapServers);
        configProps.put(ProducerConfig.KEY_SERIALIZER_CLASS_CONFIG, StringSerializer.class);
        configProps.put(ProducerConfig.VALUE_SERIALIZER_CLASS_CONFIG, JsonSerializer.class);
        configProps.put(JsonSerializer.ADD_TYPE_INFO_HEADERS, false); // <-- ОТКЛЮЧАЕМ type headers
        configProps.put(ProducerConfig.ENABLE_IDEMPOTENCE_CONFIG, true); // idempotence, если хочешь (у тебя и так есть)
        return new DefaultKafkaProducerFactory<>(configProps);
    }

    @Bean
    public KafkaTemplate<String, Order> kafkaTemplate() {
        return new KafkaTemplate<>(producerFactory());
    }
}