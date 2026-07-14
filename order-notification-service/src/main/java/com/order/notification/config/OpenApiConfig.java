package com.order.notification.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI notificationServiceOpenAPI() {
        return new OpenAPI().info(new Info()
                .title("Order Notification Service API")
                .description("Terminal step of the saga - persists notifications consumed from DEV.NOTIFICATION.Q")
                .version("v1.0.0"));
    }
}
