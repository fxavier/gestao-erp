/**
 * Catalog Module - Items, Stock Balances, Movements, and Reservations.
 * 
 * Manages the product catalog and inventory operations.
 * 
 * Responsibilities:
 * - Item and service catalog management
 * - Stock balance tracking by item and warehouse
 * - Stock movement recording with full traceability
 * - Stock reservation for sales orders
 * - Physical inventory count processing
 * 
 * Dependencies:
 * - Identity module (for authentication and authorization)
 * 
 * Key Components:
 * - ItemService: Item CRUD, search, activation
 * - StockService: Stock balance queries, movement posting, reservation management
 * - InventoryService: Physical count processing
 */
@org.springframework.modulith.ApplicationModule(
    displayName = "Catalog Module",
    allowedDependencies = "identity"
)
package com.erp.catalog;
