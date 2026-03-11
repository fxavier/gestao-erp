/**
 * Sales Module - Sales Documents, Certification, and Invoicing.
 * 
 * Manages the complete sales document lifecycle from draft to certification.
 * 
 * Responsibilities:
 * - Sales document lifecycle (draft → issued → certified)
 * - Document certification with transactional integrity
 * - Stock reservation and release
 * - Integration with ARAP and Treasury via events
 * - Multibanco reference generation (optional)
 * 
 * Dependencies:
 * - Identity module (for authentication and authorization)
 * - CRM module (for customer data)
 * - Catalog module (for items and stock operations)
 * - ARAP module (for ledger entries)
 * - Treasury module (for forecast movements)
 * 
 * Key Components:
 * - SalesDocumentService: Document CRUD, certification, cancellation
 * - SalesDocumentTypeService: Document type configuration
 * - MultibancoService: Payment reference generation (optional)
 */
@org.springframework.modulith.ApplicationModule(
    displayName = "Sales Module",
    allowedDependencies = {"identity", "crm", "catalog", "arap", "treasury"}
)
package com.erp.sales;
