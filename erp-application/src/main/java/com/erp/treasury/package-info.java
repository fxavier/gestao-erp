/**
 * Treasury Module - Cash/Bank Accounts, Movements, Forecasts, and Budgets.
 * 
 * Manages treasury operations including real movements, forecasts, and reconciliation.
 * 
 * Responsibilities:
 * - Cash and bank account management
 * - Real treasury movement recording
 * - Forecast treasury based on expected receipts/payments
 * - Budget treasury management (Phase 2)
 * - Cheque portfolio management (Phase 2)
 * - Bank statement import and reconciliation (Phase 2)
 * - Direct debit export (Phase 3)
 * 
 * Dependencies:
 * - Identity module (for authentication and authorization)
 * 
 * Key Components:
 * - TreasuryAccountService: Account management
 * - TreasuryMovementService: Real movement recording
 * - ForecastService: Forecast movement management and realization
 * - BankStatementService: Import and parsing (Phase 2)
 * - ReconciliationService: Bank reconciliation (Phase 2)
 */
@org.springframework.modulith.ApplicationModule(
    displayName = "Treasury Module",
    allowedDependencies = "identity"
)
package com.erp.treasury;
