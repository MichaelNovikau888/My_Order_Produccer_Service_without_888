package com.example.AsinchronOrder.model;

public enum OrderStatus {
    PENDING,           // Создан, ожидает обработки
    VALIDATING,        // В процессе валидации
    VALIDATED,         // Валидация пройдена
    ENRICHING,         // Обогащение данных
    ENRICHED,          // Данные обогащены
    APPLYING_RULES,    // Применение бизнес-правил
    PROCESSED,         // Бизнес-правила применены
    COMPLETING,        // Финальная обработка
    COMPLETED,         // Успешно завершён
    FAILED,            // Ошибка
    RATE_LIMITED       // Превышен лимит запросов
}
