# 🏪 Order Processing System - Асинхронная обработка заказов на цифровые книги

Полнофункциональная система обработки заказов с использованием **Spring Boot**, **Kafka**, **Redis** и **Resilience4j**.

## 📋 Описание

Система реализует полный асинхронный pipeline обработки заказов:
1. **Прием заказа** → Kafka Topic: `orders.input`
2. **Валидация** → `orders.validated`
3. **Обогащение данных** (скидки, информация о книге) → `orders.enriched`
4. **Применение бизнес-правил** (лимиты, проверки) → `orders.processed`
5. **Завершение** (отправка email, генерация лицензии) → `orders.completed`

## ✅ Реализованные критерии

### Основные
- ✅ Приложение компилируется и запускается
- ✅ Полный pipeline обработки заказов end-to-end
- ✅ Динамическое изменение лимитов заказов через REST API
- ✅ Обработка всех сценариев (успех/ошибки/лимиты)
- ✅ Сообщения проходят весь pipeline через Kafka
- ✅ Валидация обязательных полей (userId, bookId, email, price)
- ✅ Полная обработка ошибок на каждом этапе

### Дополнительные (⭐)
- ✅ **Stateful обработка** для проверки лимитов (Redis)
- ✅ **Circuit Breaker** для HTTP вызовов (Resilience4j)
- ✅ **Retry механизм** с экспоненциальной задержкой
- ✅ **Метрики и мониторинг** (Prometheus + Grafana)
- ✅ **Unit-тесты** для ключевой логики

## 🚀 Быстрый старт

### Предварительные требования
- Java 21
- Maven 3.8+
- Docker & Docker Compose

### 1. Запуск инфраструктуры

```bash
# Запуск Kafka, Redis, Prometheus, Grafana
docker-compose up -d

# Проверка статуса
docker-compose ps
```

Доступные интерфейсы:
- **Kafka UI**: http://localhost:8090
- **Redis Commander**: http://localhost:8081
- **Prometheus**: http://localhost:9090
- **Grafana**: http://localhost:3000 (admin/admin)

### 2. Сборка и запуск приложения

```bash
# Сборка
mvn clean install

# Запуск
mvn spring-boot:run
```

Приложение будет доступно на `http://localhost:8080`

## 📡 API Endpoints

### Создание заказа
```bash
curl -X POST http://localhost:8080/api/orders \
  -H "Content-Type: application/json" \
  -d '{
    "userId": "VIP001",
    "bookId": "BOOK-123",
    "email": "user@example.com",
    "price": 99.99,
    "bookTitle": "Spring Boot Mastery"
  }'
```

### Получение метрик
```bash
curl http://localhost:8080/api/orders/metrics
```

### Изменение лимитов
```bash
# Установить 180 заказов в час, 3 в минуту
curl -X PUT "http://localhost:8080/api/orders/rate-limit?ordersPerHour=180&ordersPerMinute=3"
```

### Сброс счётчика пользователя
```bash
curl -X DELETE http://localhost:8080/api/orders/user/VIP001/reset
```

### Health check
```bash
curl http://localhost:8080/api/orders/health
```

### Prometheus метрики
```bash
curl http://localhost:8080/actuator/prometheus
```

## 🧪 Тестирование

### Запуск Unit-тестов
```bash
mvn test
```

### Ручное тестирование сценариев

**1. Успешный заказ (VIP со скидкой)**
```bash
curl -X POST http://localhost:8080/api/orders \
  -H "Content-Type: application/json" \
  -d '{
    "userId": "VIP001",
    "bookId": "BOOK-001",
    "email": "vip@test.com",
    "price": 100.0
  }'
# Ожидаемая цена после скидки: 80.0 (20% VIP скидка)
```

**2. Валидация - неверный email**
```bash
curl -X POST http://localhost:8080/api/orders \
  -H "Content-Type: application/json" \
  -d '{
    "userId": "USER001",
    "bookId": "BOOK-001",
    "email": "invalid-email",
    "price": 50.0
  }'
# Ожидается: статус FAILED в топике orders.failed
```

**3. Превышение лимита**
```bash
# Отправить быстро несколько заказов
for i in {1..5}; do
  curl -X POST http://localhost:8080/api/orders \
    -H "Content-Type: application/json" \
    -d "{\"userId\":\"USER001\",\"bookId\":\"BOOK-$i\",\"email\":\"test@test.com\",\"price\":50.0}"
done
# Ожидается: 429 Too Many Requests после превышения лимита
```

**4. Бизнес-правило: лимит заказов на пользователя**
```bash
# Отправить 6 заказов от одного пользователя (лимит: 5)
for i in {1..6}; do
  curl -X POST http://localhost:8080/api/orders \
    -H "Content-Type: application/json" \
    -d "{\"userId\":\"TESTUSER\",\"bookId\":\"BOOK-$i\",\"email\":\"test@test.com\",\"price\":10.0}"
  sleep 1
done
# 6-й заказ должен упасть с ошибкой "Превышен лимит заказов"
```

## 📊 Мониторинг

### Метрики в Prometheus
1. Открыть http://localhost:9090
2. Использовать запросы:
    - `orders_total` - всего заказов
    - `orders_completed` - успешных заказов
    - `orders_failed` - ошибок
    - `orders_rate_limited` - превышений лимита
    - `orders_processing_time_seconds` - время обработки

### Визуализация в Grafana
1. Открыть http://localhost:3000 (admin/admin)
2. Add data source → Prometheus → http://prometheus:9090
3. Import dashboard или создать свой с метриками из приложения

### Kafka UI
- Открыть http://localhost:8090
- Просмотр топиков, сообщений, consumer groups
- Мониторинг offset'ов и lag'а

### Redis Commander
- Открыть http://localhost:8081
- Просмотр ключей rate limiting и user limits
- Мониторинг состояния Redis

## 🏗️ Архитектура

```
┌─────────────┐
│   Client    │
└──────┬──────┘
       │ HTTP POST /api/orders
       ▼
┌──────────────────────┐
│   OrderController    │
│  + RateLimiter       │
└──────┬───────────────┘
       │ Kafka: orders.input
       ▼
┌──────────────────────┐
│  OrderValidator      │─────► orders.validated
└──────────────────────┘
       │
       ▼
┌──────────────────────┐
│  OrderEnricher       │─────► orders.enriched
│  + CircuitBreaker    │
└──────────────────────┘
       │
       ▼
┌──────────────────────┐
│ BusinessRulesEngine  │─────► orders.processed
│  + Redis Limits      │
└──────────────────────┘
       │
       ▼
┌──────────────────────┐
│ OrderCompletion      │─────► orders.completed
│  + Retry             │
└──────────────────────┘
```

## 🔧 Конфигурация

Основные параметры в `application.yml`:

```yaml
rate-limiter:
  max-orders-per-hour: 120  # Изменяемый лимит
  max-orders-per-minute: 2  # Изменяемый лимит

business-rules:
  max-orders-per-user: 5
  high-price-threshold: 1000.0

resilience4j:
  circuitbreaker:
    instances:
      orderService:
        failureRateThreshold: 50
        waitDurationInOpenState: 10s
```

## 📂 Структура проекта

```
src/main/java/org/example/AsinchronOrder/
├── config/
│   ├── KafkaConfig.java         # Конфигурация топиков
│   └── RedisConfig.java         # Конфигурация Redis
├── controller/
│   └── OrderController.java     # REST API
├── dto/
│   └── OrderRequest.java        # DTO
├── exception/
│   └── Exceptions.java          # Кастомные исключения
├── listener/
│   └── OrderKafkaListeners.java # Kafka consumers
├── model/
│   ├── Order.java               # Модель заказа
│   └── OrderStatus.java         # Статусы
├── service/
│   ├── OrderValidatorService.java
│   ├── OrderEnricherService.java
│   ├── BusinessRulesService.java
│   ├── OrderCompletionService.java
│   ├── OrderProducerService.java
│   ├── RateLimiterService.java  # Redis rate limiting
│   └── MetricsService.java      # Prometheus метрики
└── OrderProcessingApplication.java

src/test/java/
└── service/
    ├── OrderValidatorServiceTest.java
    ├── RateLimiterServiceTest.java
    └── OrderEnricherServiceTest.java
```

## 🐛 Troubleshooting

**Kafka не подключается**
```bash
# Проверить, что Kafka запущен
docker-compose ps kafka

# Посмотреть логи
docker-compose logs kafka
```

**Redis недоступен**
```bash
# Проверить Redis
docker-compose ps redis

# Проверить подключение
redis-cli -h localhost -p 6379 ping
```

**Приложение не стартует**
```bash
# Проверить порты
netstat -an | grep 8080
netstat -an | grep 9092
netstat -an | grep 6379
```

## 📝 Логи

Приложение выводит детальные логи с эмодзи для удобства:
- 🚀 Начало обработки
- 🔍 Валидация
- 💎 Обогащение данных
- 📋 Бизнес-правила
- 🎯 Завершение
- ✅ Успех
- ❌ Ошибка
- ⛔ Rate limit
- 🔄 Retry

## 🎓 Использованные технологии

- **Spring Boot 3.2.0** - основной фреймворк
- **Spring Kafka** - интеграция с Apache Kafka
- **Spring Data Redis** - работа с Redis
- **Resilience4j** - Circuit Breaker и Retry
- **Micrometer** - метрики
- **Prometheus** - сбор метрик
- **Grafana** - визуализация
- **JUnit 5 + Mockito** - тестирование
- **Lombok** - уменьшение boilerplate кода

## 👨‍💻 Автор

Домашнее задание по асинхронной обработке заказов

## 📄 Лицензия

MIT License