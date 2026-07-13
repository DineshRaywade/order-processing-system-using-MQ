package com.order.payment.service;

import com.order.payment.entity.CompensationLogEntity;
import com.order.payment.model.OrderMessage;
import com.order.payment.repository.CompensationLogRepository;
import com.order.payment.repository.PaymentRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jms.annotation.JmsListener;
import org.springframework.stereotype.Service;

@Service
@Slf4j
public class PaymentCompensationConsumer {

    @Autowired
    private PaymentRepository paymentRepository;

    @Autowired
    private CompensationLogRepository compensationLogRepository;

    @JmsListener(destination = "${app.mq.order-failed-queue}", containerFactory = "jmsListenerContainerFactory")
    public void compensate(OrderMessage order) {
        paymentRepository.findByOrderId(order.getOrderId()).ifPresent(payment -> {
            payment.setStatus("CANCELLED");
            paymentRepository.save(payment);

            CompensationLogEntity logEntity = new CompensationLogEntity();
            logEntity.setOrderId(order.getOrderId());
            logEntity.setAction("PAYMENT_CANCELLED");
            compensationLogRepository.save(logEntity);

            log.info("Payment cancelled for orderId={}", order.getOrderId());
        });
    }
}
