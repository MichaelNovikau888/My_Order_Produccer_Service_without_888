package com.example.AsinchronOrder.config;

import jakarta.annotation.PostConstruct;
import org.apache.kafka.clients.admin.AdminClient;
import org.apache.kafka.clients.admin.AdminClientConfig;
import org.apache.kafka.clients.admin.ListTopicsResult;
import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.core.KafkaAdmin;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.TimeUnit;

import static org.apache.kafka.common.requests.DeleteAclsResponse.log;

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
    @PostConstruct
    public void testKafka() {
        try {
            AdminClient admin = AdminClient.create(Map.of(AdminClientConfig.BOOTSTRAP_SERVERS_CONFIG, "localhost:9093"));
            ListTopicsResult topics = admin.listTopics();
            topics.names().get(10, TimeUnit.SECONDS);  // 10s timeout
            log.info("Kafka подключён, топики OK");
            admin.close();
        } catch (Exception e) {
            log.error("Kafka error: " + e.getMessage());
        }
    }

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
}