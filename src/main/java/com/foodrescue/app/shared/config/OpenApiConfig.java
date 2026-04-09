package com.foodrescue.app.shared.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI foodRescueOpenAPI() {
        return new OpenAPI()
            .info(new Info()
                .title("Food Rescue API")
                .description("Turkiye odakli sifir atik surpriz paket marketplace backend API")
                .version("0.0.1-SNAPSHOT")
                .contact(new Contact()
                    .name("Food Rescue Team")))
            .addSecurityItem(new SecurityRequirement().addList("bearerAuth"))
            .components(new Components()
                .addSecuritySchemes("bearerAuth",
                    new SecurityScheme()
                        .type(SecurityScheme.Type.HTTP)
                        .scheme("bearer")
                        .bearerFormat("JWT")
                        .description("JWT Bearer token. Canli icin /auth/firebase, gelistirme icin /auth/login + /auth/verify ile alinir.")));
    }
}
