/**
 * Purchasing Module - Suppliers, Purchase Orders, Receipts, and Invoices.
 * 
 * Manages supplier relationships and purchasing operations.
 * 
 * Responsibilities:
 * - Supplier master data management
 * - Purchase order lifecycle
 * - Purchase receipt processing with stock updates
 * - Purchase invoice posting with ARAP and treasury integration
 * - Payment approval workflows (optional)
 * 
 * Dependencies:
 * - Identity module (for authentication and authorization)
 * - Catalog module (for items and stock operations)
 * - ARAP module (for ledger entries)
 * - Treasury module (for forecast movements)
 * 
 * Key Components:
 * - SupplierService: Supplier CRUD, search, activation
 * - PurchaseOrderService: PO management, receipt processing
 * - PurchaseInvoiceService: Invoice posting, payment approval
 */
@org.springframework.modulith.ApplicationModule(
    displayName = "Purchasing Module",
    allowedDependencies = {"identity", "catalog", "arap", "treasury"}
)
package com.erp.purchasing;
