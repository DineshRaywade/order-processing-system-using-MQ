package com.order.inventory.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.order.inventory.model.OrderMessage;
import com.order.inventory.repository.OutboxEventRepository;
import io.debezium.engine.ChangeEvent;
import io.debezium.engine.DebeziumEngine;
import io.debezium.engine.format.Json;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jms.core.JmsTemplate;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

@Component
@Slf4j
public class OutboxDebeziumListener {

    @Autowired
    private io.debezium.config.Configuration debeziumConnectorConfig;

    @Autowired
    private JmsTemplate jmsTemplate;

    @Autowired
    private OutboxEventRepository outboxEventRepository;

    @Autowired
    private ObjectMapper objectMapper;

    private ExecutorService executor;
    private DebeziumEngine<ChangeEvent<String, String>> engine;

    @PostConstruct
    public void start() {
        executor = Executors.newSingleThreadExecutor();

        engine = DebeziumEngine.create(Json.class)
                .using(debeziumConnectorConfig.asProperties())
                .notifying(this::handleEvent)
                .build();

        executor.execute(engine);
        log.info("Debezium outbox listener started");
    }

    private void handleEvent(ChangeEvent<String, String> event) {
        try {
            if (event.value() == null) {
                return;
            }

            JsonNode root = objectMapper.readTree(event.value());
            String op = root.path("op").asText();

            if (!"c".equals(op) && !"r".equals(op)) {
                return;
            }

            JsonNode after = root.get("after");
            if (after == null) {
                return;
            }

            Long id = after.get("id").asLong();
            String topic = after.get("topic").asText();
            String payload = after.get("payload").asText();

            OrderMessage order = objectMapper.readValue(payload, OrderMessage.class);
            jmsTemplate.convertAndSend(topic, order);

            outboxEventRepository.findById(id).ifPresent(outboxEvent -> {
                outboxEvent.setStatus("SENT");
                outboxEvent.setSentAt(LocalDateTime.now());
                outboxEventRepository.save(outboxEvent);
            });

            log.info("Debezium relay: published orderId={} to topic={}", order.getOrderId(), topic);

        } catch (Exception e) {
            log.error("Debezium relay failed to process event: {}", e.getMessage());
        }
    }

    @PreDestroy
    public void stop() throws Exception {
        if (engine != null) {
            engine.close();
        }
        if (executor != null) {
            executor.shutdown();
        }
    }
}
