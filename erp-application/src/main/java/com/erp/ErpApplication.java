package com.erp;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.modulith.Modulith;

/**
 * Main application class for the ERP System.
 * 
 * This is a modular monolith built with Spring Modulith, managing commercial and financial
 * operations including customers, suppliers, sales, purchasing, stock, invoicing, accounts
 * receivable/payable, and treasury operations.
 * 
 * Technology Stack:
 * - Java 21
 * - Spring Boot 3.2+
 * - Spring Modulith for module boundaries
 * - PostgreSQL 15+ database
 * - Flyway for database migrations
 * - Spring Security with JWT authentication
 * - jqwik for property-based testing
 */
@SpringBootApplication
@Modulith
public class ErpApplication {

    public static void main(String[] args) {
        SpringApplication.run(ErpApplication.class, args);
    }

}
