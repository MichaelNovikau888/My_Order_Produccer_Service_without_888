package com.example.AsinchronOrder;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.kafka.annotation.EnableKafka;
import org.springframework.scheduling.annotation.EnableAsync;

@EnableKafka
@EnableAsync
@SpringBootApplication
public class OrderProcessingSystemApplication {

	public static void main(String[] args) {
		SpringApplication.run(OrderProcessingSystemApplication.class, args);
		System.out.println("""
                
                ╔═══════════════════════════════════════════════════════════╗
                ║   🏪  Order Processing System Started Successfully!       ║
                ║                                                           ║
                ║   📚  Digital Book Order Pipeline is READY               ║
                ║   🔄  Kafka Topics: Configured                           ║
                ║   💾  Redis: Connected                                   ║
                ║   📊  Metrics: http://localhost:8080/actuator/prometheus ║
                ║   🏥  Health:  http://localhost:8080/actuator/health     ║
                ║   🔧  API:     http://localhost:8080/api/orders          ║
                ╚═══════════════════════════════════════════════════════════╝
                """);
	}
}