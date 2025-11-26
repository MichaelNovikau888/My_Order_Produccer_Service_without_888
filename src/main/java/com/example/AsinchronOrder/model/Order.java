package com.example.AsinchronOrder.model;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Order implements Serializable {

    private String orderId;
    private String userId;
    private String bookId;
    private String bookTitle;
    private String email;
    private Double price;
    private Double originalPrice;
    private Double discountApplied;
    private OrderStatus status;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createdAt;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updatedAt;

    private String errorMessage;
    private Integer retryCount;
    private String userType;

    // НОВОЕ: Добавим username того, кто создал заказ
    private String createdByUsername;

    public static Order createNew(String userId, String bookId, String email, Double price) {
        return Order.builder()
                .orderId(UUID.randomUUID().toString())
                .userId(userId)
                .bookId(bookId)
                .email(email)
                .price(price)
                .originalPrice(price)
                .status(OrderStatus.PENDING)
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .retryCount(0)
                .build();
    }

    // НОВОЕ: Метод для создания заказа с информацией о создателе
    public static Order createNew(String userId, String bookId, String email, Double price, String createdByUsername) {
        Order order = createNew(userId, bookId, email, price);
        order.setCreatedByUsername(createdByUsername);
        return order;
    }

    public void updateStatus(OrderStatus newStatus) {
        this.status = newStatus;
        this.updatedAt = LocalDateTime.now();
    }

    public void incrementRetryCount() {
        this.retryCount = (this.retryCount == null ? 0 : this.retryCount) + 1;
    }

    public void applyDiscount(Double discount, String userType) {
        this.discountApplied = discount;
        this.userType = userType;
        this.price = this.originalPrice * (1 - discount);
    }
}