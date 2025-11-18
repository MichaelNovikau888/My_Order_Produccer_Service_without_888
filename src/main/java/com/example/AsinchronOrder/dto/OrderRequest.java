package com.example.AsinchronOrder.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OrderRequest {
   
    @NotBlank(message = "User ID обязателен")
    private String userId;
   
    @NotBlank(message = "Book ID обязателен")
    private String bookId;
   
    @Email(message = "Некорректный формат email")
    @NotBlank(message = "Email обязателен")
    private String email;
   
    @NotNull(message = "Цена обязательна")
    @Positive(message = "Цена должна быть положительной")
    private Double price;
   
    private String bookTitle; // Опциональное поле
}