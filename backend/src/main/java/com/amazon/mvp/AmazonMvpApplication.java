package com.amazon.mvp;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;

/**
 * Main entry point for the Amazon MVP Spring Boot backend application.
 */
@SpringBootApplication
@EnableJpaAuditing
public class AmazonMvpApplication {

    /**
     * Bootstraps the Spring Boot application context.
     *
     * @param args command-line arguments
     */
    public static void main(String[] args) {
        SpringApplication.run(AmazonMvpApplication.class, args);
    }
}
