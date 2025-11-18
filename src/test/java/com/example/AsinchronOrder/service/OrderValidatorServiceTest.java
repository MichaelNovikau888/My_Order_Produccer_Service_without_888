package com.example.AsinchronOrder.service;


import com.example.AsinchronOrder.model.Order;
import com.example.AsinchronOrder.model.OrderStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.kafka.core.KafkaTemplate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class OrderValidatorServiceTest {

    @Mock
    private KafkaTemplate<String, Order> kafkaTemplate;

    @Mock
    private MetricsService metricsService;

    @InjectMocks
    private OrderValidatorService validatorService;

    private Order validOrder;

    @BeforeEach
    void setUp() {
        validOrder = Order.createNew(
                "USER001",
                "BOOK001",
                "test@example.com",
                99.99
        );
    }

    @Test
    void shouldValidateCorrectOrder() {
        // When
        validatorService.validateOrder(validOrder);

        // Then
        assertEquals(OrderStatus.VALIDATED, validOrder.getStatus());
        verify(metricsService).incrementValidatedOrders();
        verify(kafkaTemplate).send(anyString(), any(Order.class));
    }

    @Test
    void shouldFailWhenUserIdIsNull() {
        // Given
        validOrder.setUserId(null);

        // When
        validatorService.validateOrder(validOrder);

        // Then
        assertEquals(OrderStatus.FAILED, validOrder.getStatus());
        assertNotNull(validOrder.getErrorMessage());
        assertTrue(validOrder.getErrorMessage().contains("User ID"));
        verify(metricsService).incrementFailedOrders();
    }

    @Test
    void shouldFailWhenEmailIsInvalid() {
        // Given
        validOrder.setEmail("invalid-email");

        // When
        validatorService.validateOrder(validOrder);

        // Then
        assertEquals(OrderStatus.FAILED, validOrder.getStatus());
        assertTrue(validOrder.getErrorMessage().contains("email"));
    }

    @Test
    void shouldFailWhenPriceIsNegative() {
        // Given
        validOrder.setPrice(-10.0);

        // When
        validatorService.validateOrder(validOrder);

        // Then
        assertEquals(OrderStatus.FAILED, validOrder.getStatus());
        assertTrue(validOrder.getErrorMessage().contains("Цена"));
    }

    @Test
    void shouldFailWhenPriceIsZero() {
        // Given
        validOrder.setPrice(0.0);

        // When
        validatorService.validateOrder(validOrder);

        // Then
        assertEquals(OrderStatus.FAILED, validOrder.getStatus());
    }

    @Test
    void shouldFailWhenBookIdIsEmpty() {
        // Given
        validOrder.setBookId("");

        // When
        validatorService.validateOrder(validOrder);

        // Then
        assertEquals(OrderStatus.FAILED, validOrder.getStatus());
        assertTrue(validOrder.getErrorMessage().contains("Book ID"));
    }
}