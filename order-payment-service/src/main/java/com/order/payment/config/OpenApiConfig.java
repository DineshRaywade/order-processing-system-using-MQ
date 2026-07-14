package com.order.payment.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI paymentServiceOpenAPI() {
        return new OpenAPI().info(new Info()
                .title("Order Payment Service API")
                .description("Processes payments; publishes to DEV.NOTIFICATION.Q or DEV.ORDER.FAILED.PAYMENT via Outbox + Debezium")
                .version("v1.0.0"));
    }
}
