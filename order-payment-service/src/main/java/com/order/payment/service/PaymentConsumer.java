package com.order.payment.service;

import com.order.payment.model.OrderMessage;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jms.annotation.JmsListener;
import org.springframework.stereotype.Component;

@Component
@Slf4j
public class PaymentConsumer {

    @Autowired
    private PaymentService paymentService;

    @JmsListener(destination = "${app.mq.payment-queue}", containerFactory = "jmsListenerContainerFactory")
    public void receivePaymentRequest(OrderMessage order) {
        log.info("PAYMENT received: orderId={}, amount={}", order.getOrderId(), order.getTotalAmount());
        try {
            paymentService.processPayment(order);
        } catch (Exception e) {
            log.error("Payment failed for orderId={}: {}", order.getOrderId(), e.getMessage());
            paymentService.publishFailure(order);
        }
    }
}
