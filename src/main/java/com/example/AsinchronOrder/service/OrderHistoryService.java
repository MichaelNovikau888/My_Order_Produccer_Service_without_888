package com.example.AsinchronOrder.service;

import com.example.AsinchronOrder.model.Order;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.TimeUnit;

@Slf4j
@Service
@RequiredArgsConstructor
public class OrderHistoryService {
    
    private final RedisTemplate<String, Object> redisTemplate;
    
    private static final String ORDER_HISTORY_PREFIX = "order:history:";
    private static final String USER_ORDERS_PREFIX = "user:orders:";
    private static final long ORDER_TTL_DAYS = 30;
    
    /**
     * Сохранение заказа в историю
     */
    public void saveOrder(Order order) {
        try {
            // Сохраняем полную информацию о заказе
            String orderKey = ORDER_HISTORY_PREFIX + order.getOrderId();
            redisTemplate.opsForValue().set(orderKey, order, ORDER_TTL_DAYS, TimeUnit.DAYS);
            
            // Добавляем orderId в список заказов пользователя
            String userOrdersKey = USER_ORDERS_PREFIX + order.getCreatedByUsername();
            redisTemplate.opsForSet().add(userOrdersKey, order.getOrderId());
            redisTemplate.expire(userOrdersKey, ORDER_TTL_DAYS, TimeUnit.DAYS);
            
            log.debug("💾 Заказ {} сохранен в историю для пользователя {}", 
                    order.getOrderId(), order.getCreatedByUsername());
        } catch (Exception e) {
            log.error("❌ Ошибка сохранения заказа в историю: {}", order.getOrderId(), e);
        }
    }
    
    /**
     * Получение всех заказов пользователя
     */
    public List<Order> getUserOrders(String username) {
        List<Order> orders = new ArrayList<>();
        try {
            String userOrdersKey = USER_ORDERS_PREFIX + username;
            Set<Object> orderIds = redisTemplate.opsForSet().members(userOrdersKey);
            
            if (orderIds != null) {
                for (Object orderIdObj : orderIds) {
                    String orderId = orderIdObj.toString();
                    Order order = getOrderById(orderId);
                    if (order != null) {
                        orders.add(order);
                    }
                }
            }
            
            log.info("📋 Получено {} заказов для пользователя {}", orders.size(), username);
        } catch (Exception e) {
            log.error("❌ Ошибка получения заказов пользователя {}", username, e);
        }
        return orders;
    }
    
    /**
     * Получение всех заказов (для ADMIN/DIRECTOR)
     */
    public List<Order> getAllOrders() {
        List<Order> orders = new ArrayList<>();
        try {
            Set<String> keys = redisTemplate.keys(ORDER_HISTORY_PREFIX + "*");
            
            if (keys != null) {
                for (String key : keys) {
                    Object value = redisTemplate.opsForValue().get(key);
                    if (value instanceof Order) {
                        orders.add((Order) value);
                    }
                }
            }
            
            log.info("📋 Получено {} заказов всего", orders.size());
        } catch (Exception e) {
            log.error("❌ Ошибка получения всех заказов", e);
        }
        return orders;
    }
    
    /**
     * Получение заказа по ID
     */
    public Order getOrderById(String orderId) {
        try {
            String orderKey = ORDER_HISTORY_PREFIX + orderId;
            Object value = redisTemplate.opsForValue().get(orderKey);
            if (value instanceof Order) {
                return (Order) value;
            }
        } catch (Exception e) {
            log.error("❌ Ошибка получения заказа {}", orderId, e);
        }
        return null;
    }
    
    /**
     * Обновление заказа (для ADMIN)
     */
    public void updateOrder(Order order) {
        try {
            String orderKey = ORDER_HISTORY_PREFIX + order.getOrderId();
            redisTemplate.opsForValue().set(orderKey, order, ORDER_TTL_DAYS, TimeUnit.DAYS);
            log.info("✅ Заказ {} обновлен", order.getOrderId());
        } catch (Exception e) {
            log.error("❌ Ошибка обновления заказа {}", order.getOrderId(), e);
        }
    }
    
    /**
     * Удаление заказа
     */
    public void deleteOrder(String orderId) {
        try {
            Order order = getOrderById(orderId);
            if (order != null && order.getCreatedByUsername() != null) {
                // Удаляем из списка заказов пользователя
                String userOrdersKey = USER_ORDERS_PREFIX + order.getCreatedByUsername();
                redisTemplate.opsForSet().remove(userOrdersKey, orderId);
            }
            
            // Удаляем сам заказ
            String orderKey = ORDER_HISTORY_PREFIX + orderId;
            redisTemplate.delete(orderKey);
            
            log.info("🗑️ Заказ {} удален", orderId);
        } catch (Exception e) {
            log.error("❌ Ошибка удаления заказа {}", orderId, e);
        }
    }
}