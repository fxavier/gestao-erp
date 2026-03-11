/**
 * Reporting Module - Reports, Dashboards, Exports, and Compliance.
 * 
 * Provides reporting and export capabilities across all business modules.
 * 
 * Responsibilities:
 * - Sales reports (by period, customer, product)
 * - Stock shortage reports
 * - AR aging reports
 * - Treasury position reports
 * - SAF-T export for tax compliance (Phase 2)
 * - Export to CSV/XLSX formats
 * 
 * Dependencies:
 * - Identity module (for authentication and authorization)
 * - Read-only access to all other modules (no write dependencies)
 * 
 * Key Components:
 * - SalesReportService: Sales analytics
 * - StockReportService: Stock shortage analysis
 * - ARReportService: Aging reports
 * - TreasuryReportService: Position reports
 * - SAFTExportService: Compliance export (Phase 2)
 * - ExportService: Format conversion (CSV, XLSX)
 */
@org.springframework.modulith.ApplicationModule(
    displayName = "Reporting Module",
    allowedDependencies = {"identity", "crm", "catalog", "sales", "purchasing", "arap", "treasury"}
)
package com.erp.reporting;
