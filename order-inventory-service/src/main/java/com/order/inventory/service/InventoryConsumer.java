package com.order.inventory.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.order.inventory.entity.InventoryEntity;
import com.order.inventory.entity.OutboxEvent;
import com.order.inventory.model.OrderMessage;
import com.order.inventory.repository.InventoryRepository;
import com.order.inventory.repository.OutboxEventRepository;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.github.resilience4j.retry.annotation.Retry;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jms.annotation.JmsListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.concurrent.atomic.AtomicInteger;

@Service
@Slf4j
public class InventoryConsumer {

    @Autowired
    private InventoryRepository inventoryRepository;

    @Autowired
    private OutboxEventRepository outboxEventRepository;

    @Autowired
    private ObjectMapper objectMapper;

    private final AtomicInteger processedCount = new AtomicInteger(0);
    private final AtomicInteger failedCount = new AtomicInteger(0);

    @JmsListener(destination = "${app.mq.order-queue}", containerFactory = "jmsListenerContainerFactory")
    public void receiveOrder(OrderMessage order) {
        log.info("INVENTORY received: orderId={}, product={}, qty={}",
                order.getOrderId(), order.getProduct(), order.getQuantity());
        try {
            if (order.getQuantity() <= 0) {
                throw new RuntimeException("Invalid quantity: " + order.getQuantity());
            }
            reserveAndForward(order);
            processedCount.incrementAndGet();

        } catch (Exception e) {
            log.error("Inventory failed for orderId={}: {}", order.getOrderId(), e.getMessage());
            failedCount.incrementAndGet();
            publishToOutbox(order, "DEV.ORDER.FAILED.INVENTORY");
        }
    }

    @CircuitBreaker(name = "inventoryDb", fallbackMethod = "reserveFallback")
    @Retry(name = "inventoryDbRetry")
    @Transactional
    public void reserveAndForward(OrderMessage order) {
        InventoryEntity inv = new InventoryEntity();
        inv.setOrderId(order.getOrderId());
        inv.setProduct(order.getProduct());
        inv.setQuantity(order.getQuantity());
        inv.setStatus("RESERVED");
        inventoryRepository.save(inv);
        log.info("Inventory reserved for orderId={}", order.getOrderId());

        publishToOutbox(order, "DEV.PAYMENT.Q");
    }

    public void reserveFallback(OrderMessage order, Throwable t) {
        log.error("Inventory reserve fallback for orderId={} reason={}", order.getOrderId(), t.getMessage());
        publishToOutbox(order, "DEV.ORDER.FAILED.INVENTORY");
    }

    private void publishToOutbox(OrderMessage order, String topic) {
        try {
            OutboxEvent event = new OutboxEvent();
            event.setOrderId(order.getOrderId());
            event.setTopic(topic);
            event.setPayload(objectMapper.writeValueAsString(order));
            event.setStatus("PENDING");
            outboxEventRepository.save(event);
        } catch (Exception e) {
            log.error("Failed to write outbox event for orderId={}: {}", order.getOrderId(), e.getMessage());
        }
    }

    public int getProcessedCount() {
        return processedCount.get();
    }

    public int getFailedCount() {
        return failedCount.get();
    }
}
