package com.order.notification.controller;

import com.order.notification.entity.NotificationEntity;
import com.order.notification.repository.NotificationRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/notification")
@CrossOrigin(origins = "http://localhost:3000")
public class NotificationController {

    @Autowired
    private NotificationRepository notificationRepository;

    @GetMapping("/records")
    public List<NotificationEntity> getAll() {
        return notificationRepository.findAll();
    }

    @GetMapping("/health")
    public Map<String, Object> health() {
        return Map.of("service", "order-notification-service", "status", "UP", "port", 8083);
    }
}
