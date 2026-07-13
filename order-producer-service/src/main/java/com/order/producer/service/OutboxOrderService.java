package com.order.producer.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.order.producer.entity.OrderEntity;
import com.order.producer.entity.OutboxEvent;
import com.order.producer.model.OrderMessage;
import com.order.producer.repository.OrderRepository;
import com.order.producer.repository.OutboxEventRepository;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.github.resilience4j.retry.annotation.Retry;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.UUID;

@Service
@Slf4j
public class OutboxOrderService {

    @Autowired
    private OrderRepository orderRepository;

    @Autowired
    private OutboxEventRepository outboxEventRepository;

    @Autowired
    private ObjectMapper objectMapper;

    @CircuitBreaker(name = "producerDb", fallbackMethod = "placeOrderFallback")
    @Retry(name = "producerDbRetry")
    @Transactional
    public OrderMessage placeOrder(String product, int quantity, String priority) {
        try {
            OrderMessage order = new OrderMessage(
                    UUID.randomUUID().toString(), "Customer", product,
                    quantity, quantity * 99.99, LocalDateTime.now(), "PENDING", priority
            );

            OrderEntity entity = new OrderEntity();
            entity.setOrderId(order.getOrderId());
            entity.setProduct(product);
            entity.setQuantity(quantity);
            entity.setStatus("PENDING");
            orderRepository.save(entity);

            OutboxEvent event = new OutboxEvent();
            event.setOrderId(order.getOrderId());
            event.setTopic("DEV.QUEUE.1");
            event.setPayload(objectMapper.writeValueAsString(order));
            event.setStatus("PENDING");
            outboxEventRepository.save(event);

            log.info("Order saved to outbox: {}", order.getOrderId());
            return order;

        } catch (Exception e) {
            throw new RuntimeException("Failed to save order to outbox", e);
        }
    }

    public OrderMessage placeOrderFallback(String product, int quantity, String priority, Throwable t) {
        log.error("placeOrder fallback triggered: {}", t.getMessage());
        throw new RuntimeException("Order service temporarily unavailable, please retry", t);
    }
}
