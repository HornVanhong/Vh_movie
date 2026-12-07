package com.moviewebsite.api;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.cache.annotation.EnableCaching;

/** Entry point for the Movie Website REST API application. */
@SpringBootApplication
@ConfigurationPropertiesScan
@EnableCaching
public class MovieWebsiteApplication {

    public static void main(String[] args) {
        SpringApplication.run(MovieWebsiteApplication.class, args);
    }
}
