package com.order.payment.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.order.payment.entity.OutboxEvent;
import com.order.payment.entity.PaymentEntity;
import com.order.payment.model.OrderMessage;
import com.order.payment.repository.OutboxEventRepository;
import com.order.payment.repository.PaymentRepository;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.github.resilience4j.retry.annotation.Retry;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Slf4j
public class PaymentService {

    @Autowired
    private PaymentRepository paymentRepository;

    @Autowired
    private OutboxEventRepository outboxEventRepository;

    @Autowired
    private ObjectMapper objectMapper;

    @CircuitBreaker(name = "paymentDb", fallbackMethod = "processPaymentFallback")
    @Retry(name = "paymentDbRetry")
    @Transactional
    public void processPayment(OrderMessage order) {
        if (paymentRepository.existsByOrderId(order.getOrderId())) {
            log.warn("Duplicate payment ignored for {}", order.getOrderId());
            return;
        }

        PaymentEntity payment = new PaymentEntity();
        payment.setOrderId(order.getOrderId());
        payment.setAmount(order.getTotalAmount());
        payment.setProduct(order.getProduct());
        payment.setStatus("SUCCESS");
        paymentRepository.save(payment);
        log.info("Payment saved for orderId={}", order.getOrderId());

        order.setStatus("PAYMENT_SUCCESS");
        publishToOutbox(order, "DEV.NOTIFICATION.Q");
    }

    public void processPaymentFallback(OrderMessage order, Throwable t) {
        log.error("Payment fallback triggered for orderId={} reason={}", order.getOrderId(), t.getMessage());
        publishFailure(order);
    }

    public void publishFailure(OrderMessage order) {
        publishToOutbox(order, "DEV.ORDER.FAILED.PAYMENT");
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
}
