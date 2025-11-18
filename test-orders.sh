#!/bin/bash

# Цвета для вывода
GREEN='\033[0;32m'
RED='\033[0;31m'
YELLOW='\033[1;33m'
BLUE='\033[0;34m'
NC='\033[0m' # No Color

API_URL="http://localhost:8080/api/orders"

echo -e "${BLUE}╔═══════════════════════════════════════════════════════╗${NC}"
echo -e "${BLUE}║  🧪  Order Processing System - Test Suite           ║${NC}"
echo -e "${BLUE}╚═══════════════════════════════════════════════════════╝${NC}"
echo ""

# Функция для отправки заказа
send_order() {
    local user_id=$1
    local book_id=$2
    local email=$3
    local price=$4
    local description=$5

    echo -e "${YELLOW}📝 Тест: ${description}${NC}"

    response=$(curl -s -X POST ${API_URL} \
        -H "Content-Type: application/json" \
        -d "{\"userId\":\"${user_id}\",\"bookId\":\"${book_id}\",\"email\":\"${email}\",\"price\":${price}}")

    echo "Response: $response"
    echo ""
    sleep 0.5
}

# Функция для получения метрик
get_metrics() {
    echo -e "${BLUE}📊 Получение метрик...${NC}"
    curl -s ${API_URL}/metrics | jq '.'
    echo ""
}

# Тест 1: Успешные заказы с разными скидками
echo -e "${GREEN}=== Тест 1: Успешные заказы ===${NC}"
send_order "VIP001" "BOOK-001" "vip@test.com" 100.0 "VIP заказ (ожидается скидка 20%)"
send_order "PREM001" "BOOK-002" "premium@test.com" 100.0 "Premium заказ (ожидается скидка 10%)"
send_order "USER001" "BOOK-003" "user@test.com" 50.0 "Обычный заказ (без скидки)"

sleep 2

# Тест 2: Валидация - невалидные данные
echo -e "${GREEN}=== Тест 2: Ошибки валидации ===${NC}"
send_order "USER002" "BOOK-004" "invalid-email" 30.0 "Неверный email"
send_order "" "BOOK-005" "test@test.com" 40.0 "Пустой userId"
send_order "USER003" "BOOK-006" "test@test.com" -10.0 "Отрицательная цена"
send_order "USER004" "" "test@test.com" 20.0 "Пустой bookId"

sleep 2

# Тест 3: Rate Limiting
echo -e "${GREEN}=== Тест 3: Rate Limiting ===${NC}"
echo -e "${YELLOW}Отправка 5 заказов быстро (лимит: 2 в минуту)${NC}"
for i in {1..5}; do
    send_order "RATELIMIT${i}" "BOOK-10${i}" "rate@test.com" 25.0 "Rate limit test $i"
done

sleep 2

# Тест 4: Бизнес-правило - лимит заказов на пользователя
echo -e "${GREEN}=== Тест 4: Лимит заказов на пользователя (max: 5) ===${NC}"
echo "Сбрасываем счётчик для пользователя..."
curl -s -X DELETE ${API_URL}/user/LIMITUSER/reset
sleep 1

for i in {1..6}; do
    send_order "LIMITUSER" "BOOK-20${i}" "limit@test.com" 15.0 "User limit test $i"
    sleep 0.5
done

sleep 2

# Тест 5: Высокая цена (триггер дополнительной проверки)
echo -e "${GREEN}=== Тест 5: Заказ с высокой ценой (> 1000) ===${NC}"
send_order "VIP002" "BOOK-PREMIUM" "vip2@test.com" 1500.0 "Дорогой заказ"

sleep 2

# Изменение лимитов
echo -e "${GREEN}=== Тест 6: Изменение rate limits ===${NC}"
echo "Установка новых лимитов: 180/час, 3/минуту"
curl -s -X PUT "${API_URL}/rate-limit?ordersPerHour=180&ordersPerMinute=3" | jq '.'
echo ""

sleep 1

# Финальные метрики
echo -e "${BLUE}╔═══════════════════════════════════════════════════════╗${NC}"
echo -e "${BLUE}║  📊  Итоговые метрики                                ║${NC}"
echo -e "${BLUE}╚═══════════════════════════════════════════════════════╝${NC}"
get_metrics

# Health check
echo -e "${GREEN}=== Health Check ===${NC}"
curl -s ${API_URL}/health | jq '.'
echo ""

echo -e "${GREEN}✅ Тестирование завершено!${NC}"
echo ""
echo -e "${YELLOW}Рекомендации:${NC}"
echo "1. Проверьте Kafka UI (http://localhost:8090) для просмотра сообщений"
echo "2. Проверьте Redis Commander (http://localhost:8081) для rate limiting keys"
echo "3. Проверьте логи приложения для детального анализа"
echo "4. Проверьте Prometheus (http://localhost:9090) для метрик"
echo ""