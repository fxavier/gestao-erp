/**
 * ARAP Module - Accounts Receivable and Accounts Payable.
 * 
 * Manages customer and supplier ledgers, receipts, payments, and settlements.
 * 
 * Responsibilities:
 * - Customer and supplier ledger management
 * - Customer receipt processing with settlement
 * - Supplier payment processing with settlement
 * - Open item tracking and aging
 * - Bad debt management
 * - Customer-supplier netting (optional)
 * 
 * Dependencies:
 * - Identity module (for authentication and authorization)
 * 
 * Key Components:
 * - LedgerService: Ledger entry queries, balance calculations
 * - ReceiptService: Customer receipt processing and settlement
 * - PaymentService: Supplier payment processing and settlement
 */
@org.springframework.modulith.ApplicationModule(
    displayName = "ARAP Module",
    allowedDependencies = "identity"
)
package com.erp.arap;
