package com.order.inventory.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI inventoryServiceOpenAPI() {
        return new OpenAPI().info(new Info()
                .title("Order Inventory Service API")
                .description("Reserves stock; publishes to DEV.PAYMENT.Q or DEV.ORDER.FAILED.INVENTORY via Outbox + Debezium")
                .version("v1.0.0"));
    }
}
