package com.order.inventory.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.order.inventory.entity.OutboxEvent;
import com.order.inventory.model.OrderMessage;
import com.order.inventory.repository.OutboxEventRepository;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.github.resilience4j.retry.annotation.Retry;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jms.core.JmsTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;

@Service
@Slf4j
public class OutboxReconciliationService {

    @Autowired
    private OutboxEventRepository outboxEventRepository;

    @Autowired
    private JmsTemplate jmsTemplate;

    @Autowired
    private ObjectMapper objectMapper;

    @Scheduled(fixedDelay = 60000)
    public void reconcile() {
        List<OutboxEvent> pending = outboxEventRepository.findByStatus("PENDING");
        for (OutboxEvent event : pending) {
            if (event.getCreatedAt().isAfter(LocalDateTime.now().minusSeconds(30))) {
                continue;
            }
            resend(event);
        }
    }

    @CircuitBreaker(name = "mqReconcile", fallbackMethod = "resendFallback")
    @Retry(name = "mqReconcileRetry")
    public void resend(OutboxEvent event) {
        try {
            OrderMessage order = objectMapper.readValue(event.getPayload(), OrderMessage.class);
            jmsTemplate.convertAndSend(event.getTopic(), order);

            event.setStatus("SENT");
            event.setSentAt(LocalDateTime.now());
            outboxEventRepository.save(event);

            log.info("Reconciliation relay: published orderId={}", event.getOrderId());
        } catch (Exception e) {
            throw new RuntimeException("Reconciliation resend failed", e);
        }
    }

    public void resendFallback(OutboxEvent event, Throwable t) {
        log.error("Reconciliation resend fallback for orderId={} reason={}", event.getOrderId(), t.getMessage());
    }
}
