package com.nanolink;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * NanoLink MVP - URL Shortener Service
 *
 * Main application class that bootstraps the Spring Boot application.
 * This service provides URL shortening functionality with persistence and analytics.
 *
 * @author Claude Code - @Dev
 * @version 1.0.0
 */
@SpringBootApplication
public class NanoLinkApplication {

    public static void main(String[] args) {
        SpringApplication.run(NanoLinkApplication.class, args);
    }
}
