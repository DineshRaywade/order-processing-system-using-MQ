package com.order.notification.service;

import com.order.notification.model.OrderMessage;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jms.annotation.JmsListener;
import org.springframework.stereotype.Component;

@Component
@Slf4j
public class NotificationConsumer {

    @Autowired
    private NotificationService notificationService;

    @JmsListener(destination = "${app.mq.notification-queue}", containerFactory = "jmsListenerContainerFactory")
    public void receiveNotificationRequest(OrderMessage order) {
        log.info("NOTIFICATION received: orderId={}, status={}", order.getOrderId(), order.getStatus());
        notificationService.sendNotification(order.getOrderId(), order.getStatus(), order.getTotalAmount());
    }
}
