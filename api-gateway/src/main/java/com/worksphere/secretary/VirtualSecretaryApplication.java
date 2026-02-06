package com.worksphere.secretary;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Main application entry point for Virtual Secretary.
 * This is a modular monolith with api-gateway as the runnable application.
 */
@SpringBootApplication
@EnableScheduling
public class VirtualSecretaryApplication {

    static void main(String[] args) {
        SpringApplication.run(VirtualSecretaryApplication.class, args);
    }
}
