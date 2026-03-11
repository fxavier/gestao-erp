# Requirements Document

## Introduction

This document specifies the requirements for a production-ready ERP back-end system designed as a modular monolith. The system manages commercial and financial operations including customers, suppliers, sales, purchasing, stock, invoicing, accounts receivable/payable, and treasury operations. The system is built using Java 21, Spring Boot, Spring Modulith, and PostgreSQL with a focus on simplicity, maintainability, and clear modular boundaries.

## Glossary

- **ERP_System**: The complete Enterprise Resource Planning back-end system
- **Identity_Module**: Module responsible for authentication, authorization, users, roles, and permissions
- **CRM_Module**: Customer Relationship Management module handling customers, contacts, price tables, and sales representatives
- **Catalog_Module**: Module managing items, services, stock balances, movements, and inventory
- **Sales_Module**: Module handling sales documents, invoicing, certification, and delivery notes
- **Purchasing_Module**: Module managing suppliers, purchase orders, receipts, and purchase invoices
- **ARAP_Module**: Accounts Receivable and Accounts Payable module managing customer and supplier ledgers
- **Treasury_Module**: Module managing cash accounts, bank accounts, real/forecast/budget treasury, and reconciliation
- **Reporting_Module**: Module providing reports, dashboards, exports, and compliance outputs
- **Sales_Document**: Any sales-related document including invoices, delivery notes, credit notes, and debit notes
- **Certification**: The process of making a sales document immutable and triggering stock, AR, and treasury effects
- **Ledger_Entry**: A debit or credit entry in customer or supplier accounts
- **Treasury_Movement**: A cash or bank transaction in real, forecast, or budget treasury
- **Stock_Movement**: A transaction recording stock increase or decrease
- **Open_Item**: An unsettled ledger entry representing an outstanding receivable or payable

## Requirements

### Requirement 1: Multi-Company Support

**User Story:** As a system administrator, I want to manage multiple companies within a single system instance, so that I can serve multiple business entities with shared infrastructure.

#### Acceptance Criteria

1. THE ERP_System SHALL store a company identifier in all business entities
2. WHEN a user authenticates, THE Identity_Module SHALL associate the user session with one or more companies
3. THE ERP_System SHALL filter all business data queries by the active company identifier
4. THE ERP_System SHALL prevent cross-company data access unless explicitly authorized
5. WHERE a user has access to multiple companies, THE ERP_System SHALL require explicit company selection before business operations

### Requirement 2: User Authentication and Authorization

**User Story:** As a system user, I want to authenticate securely using JWT tokens, so that I can access the system with proper credentials.

#### Acceptance Criteria

1. WHEN a user submits valid credentials, THE Identity_Module SHALL issue a JWT access token with 15-minute expiration
2. WHEN a user submits valid credentials, THE Identity_Module SHALL issue a refresh token with 7-day expiration
3. WHEN a user submits a valid refresh token, THE Identity_Module SHALL issue a new access token
4. THE Identity_Module SHALL hash and store refresh tokens securely in the database
5. WHEN a refresh token is used, THE Identity_Module SHALL validate it has not been revoked
6. THE Identity_Module SHALL support token revocation for logout operations
7. THE ERP_System SHALL validate JWT access tokens on all protected endpoints
8. THE ERP_System SHALL reject requests with expired or invalid tokens

### Requirement 3: Role-Based Access Control

**User Story:** As a system administrator, I want to assign roles and permissions to users, so that I can control what actions each user can perform.

#### Acceptance Criteria

1. THE Identity_Module SHALL support creation of roles with assigned permissions
2. THE Identity_Module SHALL support assignment of roles to users
3. WHEN a user attempts a protected operation, THE ERP_System SHALL verify the user has the required permission
4. THE ERP_System SHALL deny access to operations when the user lacks required permissions
5. THE Identity_Module SHALL support permissions including SALES_DOC_CREATE, SALES_DOC_CERTIFY, STOCK_ADJUST, PURCHASE_APPROVE_PAYMENT, AR_RECEIPT_ISSUE, AP_PAYMENT_ISSUE, TREASURY_RECONCILE, and COMPLIANCE_SAFT_EXPORT

### Requirement 4: Customer Management

**User Story:** As a sales administrator, I want to manage customer records with contact information and payment terms, so that I can maintain accurate customer data for sales operations.

#### Acceptance Criteria

1. THE CRM_Module SHALL store customer records with code, name, tax identifier, address, email, phone, and active status
2. THE CRM_Module SHALL enforce unique customer codes within a company
3. THE CRM_Module SHALL validate tax identifiers according to format rules
4. THE CRM_Module SHALL associate customers with payment terms
5. THE CRM_Module SHALL support customer search by name and tax identifier
6. THE CRM_Module SHALL support customer activation and deactivation
7. THE ERP_System SHALL prevent deletion of customers referenced in sales documents

### Requirement 5: Price Table Management

**User Story:** As a sales manager, I want to assign price tables to customers, so that I can apply customer-specific pricing rules.

#### Acceptance Criteria

1. THE CRM_Module SHALL support creation of price tables with validity periods
2. THE CRM_Module SHALL associate price tables with customers
3. WHERE a customer has an assigned price table, THE Sales_Module SHALL apply prices from that table
4. WHEN a price table validity period expires, THE CRM_Module SHALL prevent its use in new sales documents
5. THE CRM_Module SHALL support multiple price tables per company

### Requirement 6: Sales Representative and Commission Management

**User Story:** As a sales manager, I want to track sales representatives and calculate commissions, so that I can manage sales team compensation.

#### Acceptance Criteria

1. THE CRM_Module SHALL store sales representative records with code, name, and active status
2. THE CRM_Module SHALL support commission rules with rate types and calculation bases
3. THE CRM_Module SHALL support commission calculation based on sales value or profit
4. WHERE a commission rule specifies only_paid, THE CRM_Module SHALL calculate commission only on settled invoices
5. THE CRM_Module SHALL associate sales representatives with sales documents

### Requirement 7: Item and Service Catalog

**User Story:** As a catalog administrator, I want to manage items and services with stock control parameters, so that I can maintain the product catalog.

#### Acceptance Criteria

1. THE Catalog_Module SHALL store item records with SKU, name, type, base unit of measure, and active status
2. THE Catalog_Module SHALL support item types including product and service
3. THE Catalog_Module SHALL enforce unique SKU codes within a company
4. WHERE an item is a product, THE Catalog_Module SHALL support stock control parameters including minimum stock, maximum stock, and allow negative stock flag
5. THE Catalog_Module SHALL support alternative units of measure with conversion factors
6. THE ERP_System SHALL prevent deletion of items referenced in documents or stock movements

### Requirement 8: Stock Balance Management

**User Story:** As a warehouse manager, I want to track stock balances by item and warehouse, so that I can monitor inventory levels.

#### Acceptance Criteria

1. THE Catalog_Module SHALL maintain stock balance records with quantity on hand, quantity reserved, and quantity pre-reserved
2. THE Catalog_Module SHALL enforce one stock balance record per item-warehouse combination
3. THE Catalog_Module SHALL calculate available quantity as quantity on hand minus quantity reserved
4. WHEN a stock movement is posted, THE Catalog_Module SHALL update the corresponding stock balance atomically
5. THE Catalog_Module SHALL use optimistic locking on stock balance updates
6. WHERE an item allows negative stock, THE Catalog_Module SHALL permit negative quantity on hand
7. WHERE an item does not allow negative stock, THE Catalog_Module SHALL reject movements that would result in negative quantity on hand

### Requirement 9: Stock Movement Recording

**User Story:** As a warehouse operator, I want to record stock movements with full traceability, so that I can track all inventory changes.

#### Acceptance Criteria

1. THE Catalog_Module SHALL record stock movements with item, warehouse, movement type, quantity, unit cost, and timestamp
2. THE Catalog_Module SHALL support movement types including receipt, issue, adjustment, transfer, and inventory adjustment
3. THE Catalog_Module SHALL associate stock movements with source documents using reference document type and identifier
4. THE Catalog_Module SHALL record the user who created each stock movement
5. THE Catalog_Module SHALL prevent modification or deletion of posted stock movements
6. WHEN a stock movement is created, THE Catalog_Module SHALL update stock balances in the same transaction

### Requirement 10: Stock Reservation

**User Story:** As a sales operator, I want to reserve stock for sales orders, so that I can guarantee product availability for customers.

#### Acceptance Criteria

1. THE Catalog_Module SHALL support stock reservation with item, warehouse, quantity, and reference document
2. THE Catalog_Module SHALL support reservation statuses including active, released, and consumed
3. WHEN a stock reservation is created, THE Catalog_Module SHALL increase the quantity reserved in stock balance
4. WHEN a stock reservation is released, THE Catalog_Module SHALL decrease the quantity reserved in stock balance
5. WHEN a stock reservation is consumed, THE Catalog_Module SHALL decrease both quantity reserved and quantity on hand in stock balance
6. THE Catalog_Module SHALL prevent reservation of more stock than available quantity

### Requirement 11: Physical Inventory Count

**User Story:** As a warehouse manager, I want to perform physical inventory counts and post adjustments, so that I can correct stock discrepancies.

#### Acceptance Criteria

1. THE Catalog_Module SHALL support creation of inventory count records with warehouse and count date
2. THE Catalog_Module SHALL support inventory count statuses including draft, in_progress, and posted
3. THE Catalog_Module SHALL record counted quantities and system quantities for each item
4. THE Catalog_Module SHALL calculate adjustment quantities as counted minus system quantities
5. WHEN an inventory count is posted, THE Catalog_Module SHALL create stock adjustment movements for all discrepancies
6. WHEN an inventory count is posted, THE Catalog_Module SHALL update stock balances in the same transaction
7. THE Catalog_Module SHALL prevent modification of posted inventory counts

### Requirement 12: Sales Document Lifecycle

**User Story:** As a sales operator, I want to create and manage sales documents through their lifecycle, so that I can process customer orders and invoices.

#### Acceptance Criteria

1. THE Sales_Module SHALL support sales document types with configuration for stock effects, AR effects, and treasury effects
2. THE Sales_Module SHALL support sales document statuses including draft, issued, certified, and cancelled
3. THE Sales_Module SHALL assign sequential document numbers per document type and company
4. THE Sales_Module SHALL store sales documents with customer, document date, currency, and total amount
5. THE Sales_Module SHALL support sales document lines with item, description, quantity, unit price, discount, VAT rate, and line total
6. WHEN a sales document is created, THE Sales_Module SHALL validate the customer is active
7. WHEN a sales document is created, THE Sales_Module SHALL initialize status to draft
8. THE Sales_Module SHALL allow modification of draft sales documents
9. THE Sales_Module SHALL prevent modification of certified sales documents

### Requirement 13: Sales Document Certification

**User Story:** As a sales operator, I want to certify sales documents, so that I can finalize invoices and trigger all business effects.

#### Acceptance Criteria

1. WHEN a sales document is certified, THE Sales_Module SHALL update the document status to certified in a single transaction
2. WHEN a sales document is certified, THE Sales_Module SHALL make critical fields immutable including document number, customer, lines, totals, and taxes
3. WHEN a sales document with stock effects is certified, THE Sales_Module SHALL create stock issue movements for all product lines in the same transaction
4. WHEN a sales document with AR effects is certified, THE Sales_Module SHALL create ledger entries in ARAP_Module in the same transaction
5. WHEN a sales document with treasury effects and credit payment terms is certified, THE Sales_Module SHALL create forecast treasury movements in the same transaction
6. WHEN a sales document is certified, THE Sales_Module SHALL calculate and store a certification hash for document integrity
7. THE Sales_Module SHALL prevent certification of sales documents with invalid data
8. THE Sales_Module SHALL require SALES_DOC_CERTIFY permission for certification operations

### Requirement 14: Sales Document Cancellation

**User Story:** As a sales manager, I want to cancel sales documents when necessary, so that I can handle document errors or customer cancellations.

#### Acceptance Criteria

1. THE Sales_Module SHALL support cancellation of draft sales documents
2. THE Sales_Module SHALL prevent cancellation of certified sales documents
3. WHEN a sales document is cancelled, THE Sales_Module SHALL update the document status to cancelled
4. WHEN a sales document with active stock reservations is cancelled, THE Sales_Module SHALL release all reservations
5. THE Sales_Module SHALL require SALES_DOC_CANCEL permission for cancellation operations

### Requirement 15: Multibanco Reference Generation

**User Story:** As a sales operator, I want to generate Multibanco payment references for sales documents, so that customers can pay using the Multibanco network.

#### Acceptance Criteria

1. WHERE Multibanco integration is enabled, THE Sales_Module SHALL support generation of Multibanco references for sales documents
2. WHEN a Multibanco reference is generated, THE Sales_Module SHALL store the entity, reference, and amount
3. THE Sales_Module SHALL support Multibanco reference statuses including pending, paid, and expired
4. THE Sales_Module SHALL validate Multibanco reference format according to network rules
5. THE Sales_Module SHALL prevent duplicate Multibanco references for the same sales document

### Requirement 16: Supplier Management

**User Story:** As a purchasing administrator, I want to manage supplier records with payment terms, so that I can maintain accurate supplier data for purchasing operations.

#### Acceptance Criteria

1. THE Purchasing_Module SHALL store supplier records with code, name, tax identifier, and active status
2. THE Purchasing_Module SHALL enforce unique supplier codes within a company
3. THE Purchasing_Module SHALL validate supplier tax identifiers according to format rules
4. THE Purchasing_Module SHALL associate suppliers with payment terms
5. THE Purchasing_Module SHALL support supplier search by name and tax identifier
6. THE Purchasing_Module SHALL support supplier activation and deactivation
7. THE ERP_System SHALL prevent deletion of suppliers referenced in purchase documents

### Requirement 17: Purchase Order Management

**User Story:** As a purchasing operator, I want to create and manage purchase orders, so that I can order products from suppliers.

#### Acceptance Criteria

1. THE Purchasing_Module SHALL support purchase order statuses including draft, sent, received, and closed
2. THE Purchasing_Module SHALL store purchase orders with supplier, order date, and status
3. THE Purchasing_Module SHALL support purchase order lines with item, quantity, and price
4. WHEN a purchase order is created, THE Purchasing_Module SHALL validate the supplier is active
5. THE Purchasing_Module SHALL allow modification of draft purchase orders
6. THE Purchasing_Module SHALL prevent modification of received or closed purchase orders

### Requirement 18: Purchase Receipt Processing

**User Story:** As a warehouse operator, I want to record receipt of purchase orders, so that I can update stock when goods arrive.

#### Acceptance Criteria

1. WHEN a purchase order is received, THE Purchasing_Module SHALL update the purchase order status to received
2. WHEN a purchase order is received, THE Purchasing_Module SHALL create stock receipt movements for all product lines in the same transaction
3. WHEN a purchase order is received, THE Purchasing_Module SHALL update stock balances in the same transaction
4. THE Purchasing_Module SHALL support partial receipts with quantity received tracking per line
5. THE Purchasing_Module SHALL prevent receipt of more quantity than ordered

### Requirement 19: Purchase Invoice Processing

**User Story:** As a purchasing operator, I want to process purchase invoices from suppliers, so that I can record supplier obligations and update accounts payable.

#### Acceptance Criteria

1. THE Purchasing_Module SHALL store purchase invoices with supplier, invoice number, invoice date, and total amount
2. THE Purchasing_Module SHALL support purchase invoice statuses including draft, posted, and paid
3. THE Purchasing_Module SHALL support purchase invoice lines with item, quantity, unit cost, and extra cost allocation
4. WHEN a purchase invoice is posted, THE Purchasing_Module SHALL create ledger entries in ARAP_Module in the same transaction
5. WHEN a purchase invoice is posted, THE Purchasing_Module SHALL create forecast treasury movements in the same transaction
6. WHERE a purchase invoice includes stock items not yet received, THE Purchasing_Module SHALL create stock receipt movements in the same transaction
7. THE Purchasing_Module SHALL support withholding tax calculation and recording
8. THE Purchasing_Module SHALL prevent modification of posted purchase invoices
9. THE Purchasing_Module SHALL require PURCHASE_POST_INVOICE permission for posting operations

### Requirement 20: Supplier Payment Approval

**User Story:** As a purchasing manager, I want to approve supplier payments before execution, so that I can control cash outflows.

#### Acceptance Criteria

1. THE Purchasing_Module SHALL support payment approval workflows with approval statuses
2. THE Purchasing_Module SHALL generate payment proposals from open supplier ledger entries
3. WHEN a payment is submitted for approval, THE Purchasing_Module SHALL validate the user has PURCHASE_APPROVE_PAYMENT permission
4. THE Purchasing_Module SHALL support approval, rejection, and modification of payment proposals
5. THE Purchasing_Module SHALL prevent payment execution without approval where approval workflow is enabled

### Requirement 21: Accounts Receivable Ledger

**User Story:** As a finance operator, I want to maintain customer ledgers with all debit and credit entries, so that I can track customer balances and outstanding invoices.

#### Acceptance Criteria

1. THE ARAP_Module SHALL store ledger entries with party type, party identifier, document reference, entry date, debit amount, credit amount, due date, and status
2. THE ARAP_Module SHALL support ledger entry statuses including open, settled, and writeoff
3. THE ARAP_Module SHALL calculate customer balance as sum of debit entries minus sum of credit entries
4. WHEN a sales document with AR effects is certified, THE ARAP_Module SHALL create a debit ledger entry
5. WHEN a customer payment is received, THE ARAP_Module SHALL create a credit ledger entry
6. THE ARAP_Module SHALL use optimistic locking on ledger entry updates
7. THE ARAP_Module SHALL support filtering ledger entries by customer, status, and due date

### Requirement 22: Accounts Payable Ledger

**User Story:** As a finance operator, I want to maintain supplier ledgers with all debit and credit entries, so that I can track supplier balances and outstanding payables.

#### Acceptance Criteria

1. THE ARAP_Module SHALL store supplier ledger entries with the same structure as customer ledger entries
2. THE ARAP_Module SHALL calculate supplier balance as sum of credit entries minus sum of debit entries
3. WHEN a purchase invoice is posted, THE ARAP_Module SHALL create a credit ledger entry
4. WHEN a supplier payment is issued, THE ARAP_Module SHALL create a debit ledger entry
5. THE ARAP_Module SHALL support filtering ledger entries by supplier, status, and due date

### Requirement 23: Customer Receipt Processing

**User Story:** As a finance operator, I want to record customer payments and settle open invoices, so that I can maintain accurate receivables.

#### Acceptance Criteria

1. WHEN a customer receipt is processed, THE ARAP_Module SHALL create a credit ledger entry in a single transaction
2. WHEN a customer receipt is processed, THE ARAP_Module SHALL settle specified open debit ledger entries in the same transaction
3. WHEN a customer receipt is processed, THE ARAP_Module SHALL update ledger entry statuses to settled in the same transaction
4. WHEN a customer receipt is processed, THE ARAP_Module SHALL create a real treasury movement in Treasury_Module in the same transaction
5. WHEN a customer receipt is processed, THE ARAP_Module SHALL mark related forecast treasury movements as realized in the same transaction
6. THE ARAP_Module SHALL validate settlement amounts match open item amounts
7. THE ARAP_Module SHALL support partial settlements with remaining balance tracking
8. THE ARAP_Module SHALL require AR_RECEIPT_ISSUE permission for receipt operations

### Requirement 24: Supplier Payment Processing

**User Story:** As a finance operator, I want to issue supplier payments and settle open invoices, so that I can maintain accurate payables.

#### Acceptance Criteria

1. WHEN a supplier payment is processed, THE ARAP_Module SHALL create a debit ledger entry in a single transaction
2. WHEN a supplier payment is processed, THE ARAP_Module SHALL settle specified open credit ledger entries in the same transaction
3. WHEN a supplier payment is processed, THE ARAP_Module SHALL update ledger entry statuses to settled in the same transaction
4. WHEN a supplier payment is processed, THE ARAP_Module SHALL create a real treasury movement in Treasury_Module in the same transaction
5. WHEN a supplier payment is processed, THE ARAP_Module SHALL mark related forecast treasury movements as realized in the same transaction
6. THE ARAP_Module SHALL validate settlement amounts match open item amounts
7. THE ARAP_Module SHALL support partial settlements with remaining balance tracking
8. THE ARAP_Module SHALL require AP_PAYMENT_ISSUE permission for payment operations

### Requirement 25: Bad Debt Management

**User Story:** As a finance manager, I want to mark uncollectible receivables as bad debts, so that I can write off uncollectible amounts.

#### Acceptance Criteria

1. THE ARAP_Module SHALL support marking open customer ledger entries as bad debts
2. WHEN a ledger entry is marked as bad debt, THE ARAP_Module SHALL update the ledger entry status to writeoff
3. WHEN a ledger entry is marked as bad debt, THE ARAP_Module SHALL record the reason and timestamp
4. THE ARAP_Module SHALL exclude bad debt entries from aging reports and collection processes
5. THE ARAP_Module SHALL require MARK_BAD_DEBT permission for bad debt operations

### Requirement 26: Customer-Supplier Netting

**User Story:** As a finance manager, I want to net balances between customers and suppliers that are the same entity, so that I can optimize cash flow.

#### Acceptance Criteria

1. WHERE a party is both a customer and a supplier, THE ARAP_Module SHALL support netting of receivable and payable balances
2. WHEN netting is executed, THE ARAP_Module SHALL create offsetting ledger entries in both customer and supplier ledgers
3. WHEN netting is executed, THE ARAP_Module SHALL settle the netted open items
4. THE ARAP_Module SHALL calculate net amount as minimum of total receivables and total payables
5. THE ARAP_Module SHALL require explicit authorization for netting operations

### Requirement 27: Real Treasury Management

**User Story:** As a treasury operator, I want to record all cash and bank transactions, so that I can track actual cash positions.

#### Acceptance Criteria

1. THE Treasury_Module SHALL store cash accounts and bank accounts with account code, name, type, and balance
2. THE Treasury_Module SHALL record treasury movements with account, movement date, movement type, amount, and reference
3. THE Treasury_Module SHALL support movement types including receipt, payment, transfer, bank_charge, and interest
4. WHEN a treasury movement is created, THE Treasury_Module SHALL update the account balance atomically
5. THE Treasury_Module SHALL use optimistic locking on account balance updates
6. THE Treasury_Module SHALL associate treasury movements with source documents using reference type and identifier
7. THE Treasury_Module SHALL prevent modification or deletion of posted treasury movements
8. THE Treasury_Module SHALL calculate account balance as sum of all movements

### Requirement 28: Forecast Treasury Management

**User Story:** As a treasury manager, I want to forecast future cash positions based on expected receipts and payments, so that I can plan cash flow.

#### Acceptance Criteria

1. THE Treasury_Module SHALL store forecast movements with expected date, amount, direction, source type, source identifier, and status
2. THE Treasury_Module SHALL support forecast movement statuses including planned, realized, and overdue
3. WHEN a sales document with credit payment terms is certified, THE Treasury_Module SHALL create a forecast receipt movement
4. WHEN a purchase invoice with credit payment terms is posted, THE Treasury_Module SHALL create a forecast payment movement
5. WHEN a customer receipt is processed, THE Treasury_Module SHALL mark the related forecast movement as realized
6. WHEN a supplier payment is processed, THE Treasury_Module SHALL mark the related forecast movement as realized
7. THE Treasury_Module SHALL calculate forecast balance by adding planned movements to real balance
8. THE Treasury_Module SHALL support forecast queries by date range

### Requirement 29: Budget Treasury Management

**User Story:** As a finance manager, I want to define treasury budgets by month and category, so that I can plan and control cash flow.

#### Acceptance Criteria

1. THE Treasury_Module SHALL store treasury budgets with year and company
2. THE Treasury_Module SHALL store budget lines with rubric code, month, and amount
3. THE Treasury_Module SHALL support budget versus actual comparison reports
4. THE Treasury_Module SHALL calculate budget variance as actual minus budget
5. THE Treasury_Module SHALL support budget queries by year, month, and rubric

### Requirement 30: Cheque Management

**User Story:** As a treasury operator, I want to manage cheque portfolios for receipts and payments, so that I can track cheque status.

#### Acceptance Criteria

1. THE Treasury_Module SHALL store cheque records with cheque number, bank, amount, and status
2. THE Treasury_Module SHALL support cheque statuses including received, deposited, cleared, bounced, and cancelled
3. WHEN a cheque is received, THE Treasury_Module SHALL create a cheque record with received status
4. WHEN a cheque is deposited, THE Treasury_Module SHALL update the cheque status to deposited
5. WHEN a cheque is cleared, THE Treasury_Module SHALL update the cheque status to cleared and create a treasury movement
6. IF a cheque bounces, THEN THE Treasury_Module SHALL update the cheque status to bounced and reverse any related treasury movements

### Requirement 31: Bank Deposit Management

**User Story:** As a treasury operator, I want to create deposit slips for multiple cheques and cash, so that I can track bank deposits.

#### Acceptance Criteria

1. THE Treasury_Module SHALL store deposit slip records with bank account, deposit date, and total amount
2. THE Treasury_Module SHALL associate cheques with deposit slips
3. WHEN a deposit slip is created, THE Treasury_Module SHALL validate all included cheques have received status
4. WHEN a deposit slip is created, THE Treasury_Module SHALL update included cheques to deposited status
5. THE Treasury_Module SHALL calculate deposit slip total as sum of all included items

### Requirement 32: Bank Statement Import

**User Story:** As a treasury operator, I want to import bank statements from files, so that I can reconcile bank transactions efficiently.

#### Acceptance Criteria

1. THE Treasury_Module SHALL support import of bank statements from standard file formats
2. THE Treasury_Module SHALL parse bank statement files and extract transaction lines
3. THE Treasury_Module SHALL store bank statement records with bank account, period start, period end, and import timestamp
4. THE Treasury_Module SHALL store bank statement lines with line date, description, amount, and reference
5. THE Treasury_Module SHALL validate bank statement format before import
6. IF a bank statement import fails validation, THEN THE Treasury_Module SHALL return descriptive error messages
7. THE Treasury_Module SHALL require TREASURY_IMPORT_STATEMENT permission for import operations

### Requirement 33: Bank Statement Parser

**User Story:** As a developer, I want to parse bank statement files into structured data, so that the system can process bank transactions.

#### Acceptance Criteria

1. WHEN a valid bank statement file is provided, THE Treasury_Module SHALL parse it into a BankStatement object
2. WHEN an invalid bank statement file is provided, THE Treasury_Module SHALL return a descriptive error
3. THE Treasury_Module SHALL format BankStatement objects back into valid bank statement files
4. FOR ALL valid BankStatement objects, parsing then formatting then parsing SHALL produce an equivalent object

### Requirement 34: Bank Reconciliation

**User Story:** As a treasury operator, I want to reconcile bank statement lines with treasury movements, so that I can verify all transactions are recorded.

#### Acceptance Criteria

1. THE Treasury_Module SHALL support matching bank statement lines with treasury movements
2. THE Treasury_Module SHALL support automatic matching based on amount, date, and reference
3. THE Treasury_Module SHALL support manual matching for unmatched lines
4. WHEN a bank statement line is matched, THE Treasury_Module SHALL record the reconciliation
5. WHEN reconciliation is completed, THE Treasury_Module SHALL calculate the difference between bank balance and system balance
6. THE Treasury_Module SHALL identify unmatched bank statement lines for investigation
7. THE Treasury_Module SHALL identify unmatched treasury movements for investigation
8. THE Treasury_Module SHALL require TREASURY_RECONCILE permission for reconciliation operations

### Requirement 35: Direct Debit Export

**User Story:** As a treasury operator, I want to export direct debit files for bank submission, so that I can collect customer payments automatically.

#### Acceptance Criteria

1. WHERE direct debit feature is enabled, THE Treasury_Module SHALL support generation of direct debit files
2. THE Treasury_Module SHALL format direct debit files according to SEPA standards
3. THE Treasury_Module SHALL include customer bank details and payment amounts in direct debit files
4. THE Treasury_Module SHALL validate customer bank details before including in direct debit files
5. THE Treasury_Module SHALL require TREASURY_EXPORT_DIRECT_DEBIT permission for export operations

### Requirement 36: Sales Reporting

**User Story:** As a sales manager, I want to view sales reports by period, customer, and product, so that I can analyze sales performance.

#### Acceptance Criteria

1. THE Reporting_Module SHALL generate sales reports with filters for date range, customer, and item
2. THE Reporting_Module SHALL calculate total sales amount, quantity sold, and number of documents
3. THE Reporting_Module SHALL support grouping by customer, item, sales representative, and time period
4. THE Reporting_Module SHALL support export of sales reports to CSV and XLSX formats
5. THE Reporting_Module SHALL filter sales reports by company identifier

### Requirement 37: Stock Shortage Reporting

**User Story:** As a warehouse manager, I want to view stock shortage reports, so that I can identify items below minimum stock levels.

#### Acceptance Criteria

1. THE Reporting_Module SHALL generate stock shortage reports listing items with quantity on hand below minimum stock
2. THE Reporting_Module SHALL calculate shortage quantity as minimum stock minus quantity on hand
3. THE Reporting_Module SHALL include item details, warehouse, current quantity, and minimum stock in shortage reports
4. THE Reporting_Module SHALL support filtering shortage reports by warehouse
5. THE Reporting_Module SHALL support export of shortage reports to CSV and XLSX formats

### Requirement 38: Accounts Receivable Aging Report

**User Story:** As a finance manager, I want to view AR aging reports, so that I can monitor overdue customer balances.

#### Acceptance Criteria

1. THE Reporting_Module SHALL generate AR aging reports with customer balances grouped by age brackets
2. THE Reporting_Module SHALL support age brackets including current, 1-30 days, 31-60 days, 61-90 days, and over 90 days
3. THE Reporting_Module SHALL calculate age as current date minus due date
4. THE Reporting_Module SHALL include customer details and total balance in aging reports
5. THE Reporting_Module SHALL exclude bad debt entries from aging reports
6. THE Reporting_Module SHALL support export of aging reports to CSV and XLSX formats

### Requirement 39: Treasury Position Reporting

**User Story:** As a treasury manager, I want to view treasury position reports showing real, forecast, and budget balances, so that I can monitor cash flow.

#### Acceptance Criteria

1. THE Reporting_Module SHALL generate treasury position reports with real balance, forecast balance, and budget balance
2. THE Reporting_Module SHALL support treasury position queries by date range
3. THE Reporting_Module SHALL calculate forecast balance as real balance plus planned forecast movements
4. THE Reporting_Module SHALL include account details and movement summaries in treasury reports
5. THE Reporting_Module SHALL support export of treasury reports to CSV and XLSX formats

### Requirement 40: SAF-T Export

**User Story:** As a compliance officer, I want to export accounting data in SAF-T format, so that I can comply with tax authority requirements.

#### Acceptance Criteria

1. WHERE SAF-T export feature is enabled, THE Reporting_Module SHALL generate SAF-T XML files
2. THE Reporting_Module SHALL format SAF-T files according to Portuguese tax authority specifications
3. THE Reporting_Module SHALL include customer data, supplier data, sales documents, purchase documents, and ledger entries in SAF-T exports
4. THE Reporting_Module SHALL validate SAF-T XML structure before export
5. THE Reporting_Module SHALL support SAF-T export for specified date ranges
6. THE Reporting_Module SHALL require COMPLIANCE_SAFT_EXPORT permission for export operations

### Requirement 41: Audit Trail

**User Story:** As a system administrator, I want to track all critical business operations with audit logs, so that I can maintain accountability and traceability.

#### Acceptance Criteria

1. THE ERP_System SHALL record audit fields on all business entities including created_at, created_by, updated_at, and updated_by
2. THE ERP_System SHALL populate audit fields automatically on entity creation and modification
3. THE ERP_System SHALL record the authenticated user identifier in created_by and updated_by fields
4. THE ERP_System SHALL prevent modification of created_at and created_by fields after entity creation
5. THE ERP_System SHALL update updated_at and updated_by fields on every entity modification

### Requirement 42: Optimistic Locking

**User Story:** As a developer, I want to prevent concurrent modification conflicts on critical entities, so that data integrity is maintained in multi-user scenarios.

#### Acceptance Criteria

1. THE ERP_System SHALL implement optimistic locking on critical entities including stock balances, ledger entries, treasury movements, and sales documents
2. THE ERP_System SHALL use version fields for optimistic locking
3. WHEN a concurrent modification conflict is detected, THE ERP_System SHALL reject the conflicting update
4. WHEN a concurrent modification conflict is detected, THE ERP_System SHALL return a descriptive error message
5. THE ERP_System SHALL increment version fields on every entity update

### Requirement 43: Transaction Boundaries

**User Story:** As a developer, I want to ensure critical business operations execute atomically, so that data consistency is maintained.

#### Acceptance Criteria

1. THE ERP_System SHALL execute sales document certification as a single database transaction
2. THE ERP_System SHALL execute customer receipt processing as a single database transaction
3. THE ERP_System SHALL execute supplier payment processing as a single database transaction
4. THE ERP_System SHALL execute purchase invoice posting as a single database transaction
5. THE ERP_System SHALL execute stock movement posting as a single database transaction
6. IF any operation within a transaction fails, THEN THE ERP_System SHALL roll back all changes in that transaction

### Requirement 44: Input Validation

**User Story:** As a developer, I want to validate all API inputs, so that invalid data is rejected before processing.

#### Acceptance Criteria

1. THE ERP_System SHALL validate all API request payloads using Bean Validation
2. THE ERP_System SHALL validate required fields are present
3. THE ERP_System SHALL validate field formats including email, tax identifier, and IBAN
4. THE ERP_System SHALL validate numeric ranges and constraints
5. WHEN validation fails, THE ERP_System SHALL return HTTP 400 status with descriptive error messages
6. THE ERP_System SHALL normalize tax identifiers, email addresses, and IBAN codes before storage

### Requirement 45: Rate Limiting

**User Story:** As a system administrator, I want to rate limit sensitive operations, so that I can prevent abuse and protect system resources.

#### Acceptance Criteria

1. THE ERP_System SHALL apply rate limiting to authentication endpoints
2. THE ERP_System SHALL apply rate limiting to sales document certification endpoints
3. THE ERP_System SHALL apply rate limiting to bank statement import endpoints
4. THE ERP_System SHALL apply rate limiting to compliance export endpoints
5. WHEN rate limit is exceeded, THE ERP_System SHALL return HTTP 429 status
6. THE ERP_System SHALL configure rate limits per endpoint and user

### Requirement 46: Database Migration Management

**User Story:** As a developer, I want to manage database schema changes with version control, so that database evolution is tracked and repeatable.

#### Acceptance Criteria

1. THE ERP_System SHALL use Flyway for database migration management
2. THE ERP_System SHALL apply database migrations automatically on application startup
3. THE ERP_System SHALL validate migration checksums to detect unauthorized changes
4. THE ERP_System SHALL record migration history in the database
5. IF a migration fails, THEN THE ERP_System SHALL prevent application startup

### Requirement 47: Error Handling

**User Story:** As a developer, I want consistent error handling across all API endpoints, so that clients receive useful error information.

#### Acceptance Criteria

1. THE ERP_System SHALL implement a global exception handler for all REST endpoints
2. THE ERP_System SHALL return structured error responses with error code, message, and timestamp
3. THE ERP_System SHALL return HTTP 400 for validation errors
4. THE ERP_System SHALL return HTTP 401 for authentication errors
5. THE ERP_System SHALL return HTTP 403 for authorization errors
6. THE ERP_System SHALL return HTTP 404 for resource not found errors
7. THE ERP_System SHALL return HTTP 409 for business rule violations and optimistic locking conflicts
8. THE ERP_System SHALL return HTTP 500 for unexpected server errors
9. THE ERP_System SHALL log all errors with sufficient context for troubleshooting
10. THE ERP_System SHALL mask sensitive data in error messages and logs

### Requirement 48: Module Dependency Enforcement

**User Story:** As a developer, I want to enforce module dependencies at compile time, so that architectural boundaries are maintained.

#### Acceptance Criteria

1. THE ERP_System SHALL use Spring Modulith to define module boundaries
2. THE ERP_System SHALL enforce that Identity_Module depends on no other modules
3. THE ERP_System SHALL enforce that CRM_Module depends only on Identity_Module
4. THE ERP_System SHALL enforce that Catalog_Module depends only on Identity_Module
5. THE ERP_System SHALL enforce that Sales_Module may depend on CRM_Module, Catalog_Module, ARAP_Module, and Treasury_Module
6. THE ERP_System SHALL enforce that Purchasing_Module may depend on Catalog_Module, ARAP_Module, and Treasury_Module
7. THE ERP_System SHALL enforce that Reporting_Module has read-only access to all modules
8. THE ERP_System SHALL fail compilation when module dependency rules are violated
9. THE ERP_System SHALL provide Modulith tests to validate module structure

### Requirement 49: Application Events

**User Story:** As a developer, I want to use application events for secondary effects, so that modules can react to business events without tight coupling.

#### Acceptance Criteria

1. THE ERP_System SHALL use Spring application events for cross-module communication
2. WHEN a sales document is certified, THE Sales_Module SHALL publish a SalesDocumentCertified event
3. WHEN a purchase invoice is posted, THE Purchasing_Module SHALL publish a PurchaseInvoicePosted event
4. WHEN a customer receipt is issued, THE ARAP_Module SHALL publish a ReceiptIssued event
5. WHEN a supplier payment is issued, THE ARAP_Module SHALL publish a SupplierPaymentIssued event
6. THE ERP_System SHALL process all event handlers within the same transaction as the event publisher
7. THE ERP_System SHALL not use external message brokers for application events

### Requirement 50: REST API Design

**User Story:** As an API consumer, I want consistent and well-designed REST APIs, so that I can integrate with the system easily.

#### Acceptance Criteria

1. THE ERP_System SHALL follow REST conventions for resource naming and HTTP methods
2. THE ERP_System SHALL use HTTP GET for read operations
3. THE ERP_System SHALL use HTTP POST for create operations
4. THE ERP_System SHALL use HTTP PUT for update operations
5. THE ERP_System SHALL use HTTP DELETE for delete operations
6. THE ERP_System SHALL return HTTP 201 for successful resource creation with Location header
7. THE ERP_System SHALL return HTTP 204 for successful operations with no response body
8. THE ERP_System SHALL support pagination for list endpoints with page, size, and sort parameters
9. THE ERP_System SHALL return pagination metadata including total elements, total pages, and current page
10. THE ERP_System SHALL use JSON for request and response payloads
11. THE ERP_System SHALL use ISO 8601 format for date and timestamp fields
12. THE ERP_System SHALL use consistent field naming conventions in JSON payloads

---

## Document Status

This requirements document represents Phase 1 of the ERP system specification. The requirements focus on core functionality including authentication, customer management, catalog and stock, sales invoicing with certification, accounts receivable/payable, and basic treasury operations.

The requirements follow EARS patterns for structural compliance and INCOSE quality rules for clarity, testability, and completeness. All requirements are written to be verifiable through testing and implementation.

Future phases will expand on treasury forecasting and budgeting, bank reconciliation, advanced purchasing workflows, and compliance reporting features.
