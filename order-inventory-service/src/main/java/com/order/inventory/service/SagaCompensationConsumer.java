package com.order.inventory.service;

import com.order.inventory.entity.CompensationLogEntity;
import com.order.inventory.model.OrderMessage;
import com.order.inventory.repository.CompensationLogRepository;
import com.order.inventory.repository.InventoryRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jms.annotation.JmsListener;
import org.springframework.stereotype.Service;

@Service
@Slf4j
public class SagaCompensationConsumer {

    @Autowired
    private InventoryRepository inventoryRepository;

    @Autowired
    private CompensationLogRepository compensationLogRepository;

    @JmsListener(destination = "${app.mq.order-failed-queue}", containerFactory = "jmsListenerContainerFactory")
    public void compensate(OrderMessage order) {
        inventoryRepository.findByOrderId(order.getOrderId()).ifPresent(inv -> {
            inv.setStatus("RELEASED");
            inventoryRepository.save(inv);

            CompensationLogEntity logEntity = new CompensationLogEntity();
            logEntity.setOrderId(order.getOrderId());
            logEntity.setAction("INVENTORY_RELEASED");
            compensationLogRepository.save(logEntity);

            log.info("Inventory released for orderId={}", order.getOrderId());
        });
    }
}
