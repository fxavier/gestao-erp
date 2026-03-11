/**
 * CRM Module - Customer Relationship Management.
 * 
 * Manages customers, contacts, price tables, and sales representatives.
 * 
 * Responsibilities:
 * - Customer master data management
 * - Price table assignment
 * - Sales representative tracking
 * - Commission calculation rules
 * 
 * Dependencies:
 * - Identity module (for authentication and authorization)
 * 
 * Key Components:
 * - CustomerService: Customer CRUD, search, activation
 * - PriceTableService: Price table management and assignment
 * - SalesRepService: Sales representative management
 */
@org.springframework.modulith.ApplicationModule(
    displayName = "CRM Module",
    allowedDependencies = "identity"
)
package com.erp.crm;
