package com.omerfarukteam.footballteamservice.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI footballOpenAPI() {
        return new OpenAPI().info(new Info()
                .title("Football Team Service API")
                .description("Futbol kulüp/takım/oyuncu yönetimi. Kadro kuralları: en fazla 18 oyuncu, 6 yabancı, 2 kaleci.")
                .version("v1"));
    }
}
