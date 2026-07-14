package com.order.producer.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI producerServiceOpenAPI() {
        return new OpenAPI().info(new Info()
                .title("Order Producer Service API")
                .description("Places orders via the Outbox pattern; relayed to IBM MQ (DEV.QUEUE.1) by Debezium")
                .version("v1.0.0"));
    }
}
