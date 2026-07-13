package com.order.producer.consumer;

import com.order.producer.entity.OrderEntity;
import com.order.producer.model.OrderMessage;
import com.order.producer.repository.OrderRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jms.annotation.JmsListener;
import org.springframework.stereotype.Component;

@Component
@Slf4j
public class OrderFailureConsumer {

    @Autowired
    private OrderRepository orderRepository;

    @JmsListener(destination = "DEV.ORDER.FAILED.INVENTORY", containerFactory = "jmsListenerContainerFactory")
    public void handleInventoryFailure(OrderMessage order) {
        markFailed(order, "FAILED_INVENTORY");
    }

    @JmsListener(destination = "DEV.ORDER.FAILED.PAYMENT", containerFactory = "jmsListenerContainerFactory")
    public void handlePaymentFailure(OrderMessage order) {
        markFailed(order, "FAILED_PAYMENT");
    }

    private void markFailed(OrderMessage order, String status) {
        orderRepository.findById(order.getOrderId()).ifPresent(entity -> {
            entity.setStatus(status);
            orderRepository.save(entity);
            log.info("Order {} marked as {}", order.getOrderId(), status);
        });
    }
}
