package com.moviewebsite.api.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Configures OpenAPI metadata for Swagger UI and generated API docs. */
@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI movieWebsiteOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("Movie Website API")
                        .version("1.0.0")
                        .description("REST API for the Movie Discovery Website"));
    }
}
