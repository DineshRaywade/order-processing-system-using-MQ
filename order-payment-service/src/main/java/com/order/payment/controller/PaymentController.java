package com.order.payment.controller;

import com.order.payment.entity.PaymentEntity;
import com.order.payment.repository.PaymentRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/payment")
@CrossOrigin(origins = "http://localhost:3000")
public class PaymentController {

    @Autowired
    private PaymentRepository paymentRepository;

    @GetMapping("/records")
    public List<PaymentEntity> getAll() {
        return paymentRepository.findAll();
    }

    @GetMapping("/health")
    public Map<String, Object> health() {
        return Map.of("service", "order-payment-service", "status", "UP", "port", 8082);
    }
}
