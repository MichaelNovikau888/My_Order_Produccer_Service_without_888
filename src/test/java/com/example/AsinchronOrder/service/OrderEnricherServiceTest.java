package com.example.AsinchronOrder.service;

import com.example.AsinchronOrder.model.Order;
import com.example.AsinchronOrder.model.OrderStatus;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.kafka.core.KafkaTemplate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class OrderEnricherServiceTest {

    @Mock
    private KafkaTemplate<String, Order> kafkaTemplate;

    @Mock
    private MetricsService metricsService;

    @InjectMocks
    private OrderEnricherService enricherService;

    @Test
    void shouldApplyVipDiscount() {
        // Given
        Order order = Order.createNew("VIP001", "BOOK001", "test@test.com", 100.0);

        // When
        enricherService.enrichOrder(order);

        // Then
        assertEquals(80.0, order.getPrice()); // 20% скидка
        assertEquals("VIP", order.getUserType());
        assertEquals(100.0, order.getOriginalPrice());
        assertEquals(0.20, order.getDiscountApplied());
        verify(metricsService).incrementEnrichedOrders();
        verify(kafkaTemplate).send(anyString(), any(Order.class));
    }

    @Test
    void shouldApplyPremiumDiscount() {
        // Given
        Order order = Order.createNew("PREM001", "BOOK001", "test@test.com", 100.0);

        // When
        enricherService.enrichOrder(order);

        // Then
        assertEquals(90.0, order.getPrice()); // 10% скидка
        assertEquals("PREMIUM", order.getUserType());
        assertEquals(100.0, order.getOriginalPrice());
        assertEquals(0.10, order.getDiscountApplied());
    }

    @Test
    void shouldNotApplyDiscountForRegularUser() {
        // Given
        Order order = Order.createNew("USER001", "BOOK001", "test@test.com", 100.0);

        // When
        enricherService.enrichOrder(order);

        // Then
        assertEquals(100.0, order.getPrice()); // Без скидки
        assertEquals("REGULAR", order.getUserType());
        assertNull(order.getDiscountApplied());
    }

    @Test
    void shouldEnrichBookTitle() {
        // Given
        Order order = Order.createNew("USER001", "BOOK123", "test@test.com", 50.0);
        order.setBookTitle(null);

        // When
        enricherService.enrichOrder(order);

        // Then
        assertNotNull(order.getBookTitle());
        assertTrue(order.getBookTitle().contains("BOOK123"));
    }

    @Test
    void shouldUpdateStatusToEnriched() {
        // Given
        Order order = Order.createNew("USER001", "BOOK001", "test@test.com", 75.0);

        // When
        enricherService.enrichOrder(order);

        // Then
        assertEquals(OrderStatus.ENRICHED, order.getStatus());
    }

    @Test
    void shouldCalculateCorrectPriceWithVipDiscount() {
        // Given
        Order order = Order.createNew("VIP999", "BOOK001", "test@test.com", 250.0);

        // When
        enricherService.enrichOrder(order);

        // Then
        assertEquals(200.0, order.getPrice()); // 250 * 0.8 = 200
        assertEquals(250.0, order.getOriginalPrice());
    }
}