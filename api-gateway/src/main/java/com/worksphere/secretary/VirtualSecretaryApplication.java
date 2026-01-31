package com.worksphere.secretary;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Main application entry point for Virtual Secretary.
 * This is a modular monolith with api-gateway as the runnable application.
 */
@SpringBootApplication
public class VirtualSecretaryApplication {

    static void main(String[] args) {
        SpringApplication.run(VirtualSecretaryApplication.class, args);
    }
}
