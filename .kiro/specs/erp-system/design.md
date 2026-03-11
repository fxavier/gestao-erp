# Design Document: ERP System

## Overview

This design document specifies the technical architecture for a production-ready ERP back-end system built as a modular monolith. The system manages commercial and financial operations including customers, suppliers, sales, purchasing, stock, invoicing, accounts receivable/payable, and treasury operations.

### Technology Stack

- **Language**: Java 21
- **Framework**: Spring Boot 3.2+
- **Architecture**: Spring Modulith for modular monolith structure
- **Database**: PostgreSQL 15+
- **ORM**: Spring Data JPA with Hibernate
- **Migration**: Flyway for database version control
- **Security**: Spring Security with JWT authentication
- **API**: REST with Spring Web MVC
- **Testing**: JUnit 5, Mockito, Testcontainers for integration tests

### Design Principles

1. **Simplicity**: Favor explicit, straightforward implementations over clever abstractions
2. **Modularity**: Clear module boundaries enforced at compile time via Spring Modulith
3. **Transactional Correctness**: Critical operations execute atomically with proper isolation
4. **Optimistic Locking**: Prevent concurrent modification conflicts on critical entities
5. **Event-Driven Secondary Effects**: Use in-process application events for cross-module reactions
6. **No Overengineering**: Avoid unnecessary patterns, frameworks, or abstractions

### Phase 1 MVP Scope

Phase 1 focuses on core functionality:
- Multi-company support with data isolation
- JWT authentication and role-based access control
- Customer and supplier management
- Item catalog with stock control
- Sales document lifecycle with certification
- Purchase orders and receipts
- Accounts receivable and payable ledgers
- Basic treasury operations (real movements)
- Essential reporting (sales, stock, AR aging)


## Architecture

### Module Structure

The system is organized into distinct modules using Spring Modulith. Each module is a Java package with enforced boundaries.

```
com.erp
├── identity          // Authentication, users, roles, permissions
├── crm               // Customers, contacts, price tables, sales reps
├── catalog           // Items, stock balances, movements, reservations
├── sales             // Sales documents, certification, invoicing
├── purchasing        // Suppliers, purchase orders, receipts, invoices
├── arap              // AR/AP ledgers, receipts, payments, settlements
├── treasury          // Cash/bank accounts, movements, forecasts, budgets
└── reporting         // Reports, exports, compliance (SAF-T)
```

### Module Dependencies

```mermaid
graph TD
    Identity[Identity Module]
    CRM[CRM Module]
    Catalog[Catalog Module]
    Sales[Sales Module]
    Purchasing[Purchasing Module]
    ARAP[ARAP Module]
    Treasury[Treasury Module]
    Reporting[Reporting Module]
    
    CRM --> Identity
    Catalog --> Identity
    Sales --> Identity
    Sales --> CRM
    Sales --> Catalog
    Sales --> ARAP
    Sales --> Treasury
    Purchasing --> Identity
    Purchasing --> Catalog
    Purchasing --> ARAP
    Purchasing --> Treasury
    ARAP --> Identity
    Treasury --> Identity
    Reporting --> Identity
    Reporting -.read-only.-> CRM
    Reporting -.read-only.-> Catalog
    Reporting -.read-only.-> Sales
    Reporting -.read-only.-> Purchasing
    Reporting -.read-only.-> ARAP
    Reporting -.read-only.-> Treasury
```

**Dependency Rules**:
- Identity module has no dependencies (foundation layer)
- CRM and Catalog depend only on Identity
- Sales and Purchasing depend on Identity, domain modules, ARAP, and Treasury
- ARAP and Treasury depend only on Identity
- Reporting has read-only access to all modules (no write dependencies)

These rules are enforced at compile time using Spring Modulith's `@ApplicationModule` annotations and verified with Modulith tests.


### Multi-Company Architecture

All business entities include a `companyId` field. Data isolation is enforced at multiple layers:

1. **Database Level**: All queries include `WHERE company_id = ?` predicates
2. **JPA Level**: Entity listeners automatically filter by company context
3. **Service Level**: Company context extracted from JWT token and validated
4. **API Level**: Company selection required before business operations

**Company Context Flow**:
```
JWT Token → Security Filter → CompanyContext ThreadLocal → Service Layer → Repository Layer
```

### Transaction Boundaries

Critical business operations execute as single database transactions:

1. **Sales Document Certification**: Document update + stock movements + AR ledger entries + treasury forecast
2. **Customer Receipt Processing**: Credit ledger entry + settlement of open items + real treasury movement + forecast realization
3. **Supplier Payment Processing**: Debit ledger entry + settlement of open items + real treasury movement + forecast realization
4. **Purchase Invoice Posting**: Ledger entries + treasury forecast + optional stock receipts
5. **Stock Movement Posting**: Movement record + stock balance update

All operations within a transaction boundary use `@Transactional` with default propagation (REQUIRED) and isolation (READ_COMMITTED).

### Event-Driven Architecture

Secondary effects are triggered via Spring application events within the same transaction:

**Event Flow Example (Sales Certification)**:
```
1. SalesService.certify() starts transaction
2. Update sales document status to CERTIFIED
3. Publish SalesDocumentCertifiedEvent
4. StockEventHandler creates stock movements (same transaction)
5. ARAPEventHandler creates ledger entries (same transaction)
6. TreasuryEventHandler creates forecast movements (same transaction)
7. Transaction commits (all or nothing)
```

**Key Events**:
- `SalesDocumentCertifiedEvent`: Triggers stock, ARAP, treasury effects
- `PurchaseInvoicePostedEvent`: Triggers ARAP, treasury, optional stock effects
- `ReceiptIssuedEvent`: Triggers treasury real movement and forecast realization
- `SupplierPaymentIssuedEvent`: Triggers treasury real movement and forecast realization

Events are processed synchronously within the publisher's transaction. No external message brokers are used.


## Components and Interfaces

### Identity Module

**Responsibilities**:
- User authentication with JWT tokens
- Role-based access control
- Permission validation
- Token lifecycle management (issue, refresh, revoke)

**Key Components**:
- `AuthenticationService`: Handles login, token generation, refresh, logout
- `JwtTokenProvider`: Creates and validates JWT tokens
- `UserRepository`: User entity persistence
- `RoleRepository`: Role and permission persistence
- `RefreshTokenRepository`: Refresh token storage with hashing

**API Endpoints**:
```
POST   /api/auth/login          - Authenticate and receive tokens
POST   /api/auth/refresh        - Refresh access token
POST   /api/auth/logout         - Revoke refresh token
GET    /api/users               - List users (paginated)
POST   /api/users               - Create user
PUT    /api/users/{id}          - Update user
GET    /api/roles               - List roles
POST   /api/roles               - Create role with permissions
```

**Security Configuration**:
- Access token: 15-minute expiration, signed with HS256
- Refresh token: 7-day expiration, hashed with BCrypt before storage
- Password hashing: BCrypt with strength 12
- Rate limiting: 5 login attempts per minute per IP

### CRM Module

**Responsibilities**:
- Customer master data management
- Price table assignment
- Sales representative tracking
- Commission calculation rules

**Key Components**:
- `CustomerService`: Customer CRUD, search, activation
- `PriceTableService`: Price table management and assignment
- `SalesRepService`: Sales representative management
- `CustomerRepository`, `PriceTableRepository`, `SalesRepRepository`

**API Endpoints**:
```
GET    /api/customers           - List customers (paginated, searchable)
POST   /api/customers           - Create customer
PUT    /api/customers/{id}      - Update customer
DELETE /api/customers/{id}      - Delete customer (if not referenced)
GET    /api/price-tables        - List price tables
POST   /api/price-tables        - Create price table
GET    /api/sales-reps          - List sales representatives
POST   /api/sales-reps          - Create sales representative
```


### Catalog Module

**Responsibilities**:
- Item and service catalog management
- Stock balance tracking by item and warehouse
- Stock movement recording with full traceability
- Stock reservation for sales orders
- Physical inventory count processing

**Key Components**:
- `ItemService`: Item CRUD, search, activation
- `StockService`: Stock balance queries, movement posting, reservation management
- `InventoryService`: Physical count processing
- `ItemRepository`, `StockBalanceRepository`, `StockMovementRepository`, `StockReservationRepository`

**API Endpoints**:
```
GET    /api/items               - List items (paginated, searchable)
POST   /api/items               - Create item
PUT    /api/items/{id}          - Update item
GET    /api/stock/balances      - Query stock balances by item/warehouse
POST   /api/stock/movements     - Post stock movement
GET    /api/stock/movements     - List stock movements (filtered)
POST   /api/stock/reservations  - Create stock reservation
PUT    /api/stock/reservations/{id}/release - Release reservation
POST   /api/inventory/counts    - Create inventory count
PUT    /api/inventory/counts/{id}/post - Post inventory count
```

**Stock Movement Types**:
- `RECEIPT`: Increase stock (from purchase receipt)
- `ISSUE`: Decrease stock (from sales certification)
- `ADJUSTMENT`: Manual adjustment (positive or negative)
- `TRANSFER`: Move between warehouses
- `INVENTORY_ADJUSTMENT`: From physical count posting

### Sales Module

**Responsibilities**:
- Sales document lifecycle (draft → issued → certified)
- Document certification with transactional integrity
- Stock reservation and release
- Integration with ARAP and Treasury via events
- Multibanco reference generation (optional)

**Key Components**:
- `SalesDocumentService`: Document CRUD, certification, cancellation
- `SalesDocumentTypeService`: Document type configuration
- `MultibancoService`: Payment reference generation (optional)
- `SalesDocumentRepository`, `SalesDocumentLineRepository`

**API Endpoints**:
```
GET    /api/sales/documents     - List sales documents (paginated, filtered)
POST   /api/sales/documents     - Create sales document (draft)
GET    /api/sales/documents/{id} - Get sales document details
PUT    /api/sales/documents/{id} - Update sales document (draft only)
POST   /api/sales/documents/{id}/certify - Certify sales document
POST   /api/sales/documents/{id}/cancel - Cancel sales document
POST   /api/sales/documents/{id}/multibanco - Generate Multibanco reference
```

**Certification Process**:
1. Validate document is in draft status
2. Validate customer is active
3. Validate all lines have valid items and quantities
4. Update document status to CERTIFIED
5. Calculate and store certification hash
6. Publish `SalesDocumentCertifiedEvent`
7. Event handlers create stock movements, AR ledger entries, treasury forecasts
8. All operations commit in single transaction


### Purchasing Module

**Responsibilities**:
- Supplier master data management
- Purchase order lifecycle
- Purchase receipt processing with stock updates
- Purchase invoice posting with ARAP and treasury integration
- Payment approval workflows (optional)

**Key Components**:
- `SupplierService`: Supplier CRUD, search, activation
- `PurchaseOrderService`: PO management, receipt processing
- `PurchaseInvoiceService`: Invoice posting, payment approval
- `SupplierRepository`, `PurchaseOrderRepository`, `PurchaseInvoiceRepository`

**API Endpoints**:
```
GET    /api/suppliers           - List suppliers (paginated, searchable)
POST   /api/suppliers           - Create supplier
PUT    /api/suppliers/{id}      - Update supplier
GET    /api/purchase/orders     - List purchase orders
POST   /api/purchase/orders     - Create purchase order
POST   /api/purchase/orders/{id}/receive - Receive purchase order
GET    /api/purchase/invoices   - List purchase invoices
POST   /api/purchase/invoices   - Create purchase invoice
POST   /api/purchase/invoices/{id}/post - Post purchase invoice
```

### ARAP Module

**Responsibilities**:
- Customer and supplier ledger management
- Customer receipt processing with settlement
- Supplier payment processing with settlement
- Open item tracking and aging
- Bad debt management
- Customer-supplier netting (optional)

**Key Components**:
- `LedgerService`: Ledger entry queries, balance calculations
- `ReceiptService`: Customer receipt processing and settlement
- `PaymentService`: Supplier payment processing and settlement
- `LedgerEntryRepository`

**API Endpoints**:
```
GET    /api/arap/ledger/customer/{id} - Get customer ledger entries
GET    /api/arap/ledger/supplier/{id} - Get supplier ledger entries
GET    /api/arap/open-items/customer/{id} - Get open customer items
GET    /api/arap/open-items/supplier/{id} - Get open supplier items
POST   /api/arap/receipts       - Process customer receipt
POST   /api/arap/payments       - Process supplier payment
POST   /api/arap/bad-debt       - Mark ledger entry as bad debt
POST   /api/arap/netting        - Execute customer-supplier netting
```

**Receipt Processing Flow**:
1. Validate customer and open items exist
2. Create credit ledger entry
3. Settle specified open debit items
4. Update ledger entry statuses to SETTLED
5. Publish `ReceiptIssuedEvent`
6. Treasury handler creates real movement and realizes forecast
7. All operations commit in single transaction


### Treasury Module

**Responsibilities**:
- Cash and bank account management
- Real treasury movement recording
- Forecast treasury based on expected receipts/payments
- Budget treasury management (Phase 2)
- Cheque portfolio management (Phase 2)
- Bank statement import and reconciliation (Phase 2)
- Direct debit export (Phase 3)

**Key Components**:
- `TreasuryAccountService`: Account management
- `TreasuryMovementService`: Real movement recording
- `ForecastService`: Forecast movement management and realization
- `BankStatementService`: Import and parsing (Phase 2)
- `ReconciliationService`: Bank reconciliation (Phase 2)
- `TreasuryAccountRepository`, `TreasuryMovementRepository`, `ForecastMovementRepository`

**API Endpoints (Phase 1)**:
```
GET    /api/treasury/accounts   - List treasury accounts
POST   /api/treasury/accounts   - Create treasury account
GET    /api/treasury/movements  - List real movements (filtered)
POST   /api/treasury/movements  - Create real movement
GET    /api/treasury/forecast   - Query forecast movements
GET    /api/treasury/position   - Get treasury position (real + forecast)
```

### Reporting Module

**Responsibilities**:
- Sales reports (by period, customer, product)
- Stock shortage reports
- AR aging reports
- Treasury position reports
- SAF-T export for tax compliance (Phase 2)
- Export to CSV/XLSX formats

**Key Components**:
- `SalesReportService`: Sales analytics
- `StockReportService`: Stock shortage analysis
- `ARReportService`: Aging reports
- `TreasuryReportService`: Position reports
- `SAFTExportService`: Compliance export (Phase 2)
- `ExportService`: Format conversion (CSV, XLSX)

**API Endpoints**:
```
GET    /api/reports/sales       - Generate sales report
GET    /api/reports/stock/shortage - Generate stock shortage report
GET    /api/reports/ar/aging    - Generate AR aging report
GET    /api/reports/treasury/position - Generate treasury position report
POST   /api/reports/saft/export - Export SAF-T XML (Phase 2)
```


## Data Models

### Common Patterns

All business entities include:
- `id`: UUID primary key
- `companyId`: UUID foreign key to company table
- `version`: Integer for optimistic locking
- `createdAt`: Timestamp (audit)
- `createdBy`: UUID reference to user (audit)
- `updatedAt`: Timestamp (audit)
- `updatedBy`: UUID reference to user (audit)

### Identity Module Entities

**User**
```sql
CREATE TABLE users (
    id UUID PRIMARY KEY,
    username VARCHAR(50) UNIQUE NOT NULL,
    email VARCHAR(255) UNIQUE NOT NULL,
    password_hash VARCHAR(255) NOT NULL,
    active BOOLEAN NOT NULL DEFAULT true,
    version INTEGER NOT NULL DEFAULT 0,
    created_at TIMESTAMP NOT NULL,
    created_by UUID,
    updated_at TIMESTAMP NOT NULL,
    updated_by UUID
);
```

**Role**
```sql
CREATE TABLE roles (
    id UUID PRIMARY KEY,
    name VARCHAR(50) UNIQUE NOT NULL,
    description VARCHAR(255),
    version INTEGER NOT NULL DEFAULT 0,
    created_at TIMESTAMP NOT NULL,
    created_by UUID,
    updated_at TIMESTAMP NOT NULL,
    updated_by UUID
);
```

**Permission**
```sql
CREATE TABLE permissions (
    id UUID PRIMARY KEY,
    code VARCHAR(50) UNIQUE NOT NULL,
    description VARCHAR(255),
    created_at TIMESTAMP NOT NULL
);
```

**UserRole** (many-to-many)
```sql
CREATE TABLE user_roles (
    user_id UUID NOT NULL REFERENCES users(id),
    role_id UUID NOT NULL REFERENCES roles(id),
    PRIMARY KEY (user_id, role_id)
);
```

**RolePermission** (many-to-many)
```sql
CREATE TABLE role_permissions (
    role_id UUID NOT NULL REFERENCES roles(id),
    permission_id UUID NOT NULL REFERENCES permissions(id),
    PRIMARY KEY (role_id, permission_id)
);
```

**RefreshToken**
```sql
CREATE TABLE refresh_tokens (
    id UUID PRIMARY KEY,
    user_id UUID NOT NULL REFERENCES users(id),
    token_hash VARCHAR(255) NOT NULL,
    expires_at TIMESTAMP NOT NULL,
    revoked BOOLEAN NOT NULL DEFAULT false,
    created_at TIMESTAMP NOT NULL
);

CREATE INDEX idx_refresh_tokens_user ON refresh_tokens(user_id);
CREATE INDEX idx_refresh_tokens_expires ON refresh_tokens(expires_at);
```


### CRM Module Entities

**Customer**
```sql
CREATE TABLE customers (
    id UUID PRIMARY KEY,
    company_id UUID NOT NULL,
    code VARCHAR(20) NOT NULL,
    name VARCHAR(255) NOT NULL,
    tax_identifier VARCHAR(20) NOT NULL,
    address TEXT,
    email VARCHAR(255),
    phone VARCHAR(20),
    payment_terms VARCHAR(50),
    price_table_id UUID REFERENCES price_tables(id),
    active BOOLEAN NOT NULL DEFAULT true,
    version INTEGER NOT NULL DEFAULT 0,
    created_at TIMESTAMP NOT NULL,
    created_by UUID,
    updated_at TIMESTAMP NOT NULL,
    updated_by UUID,
    UNIQUE (company_id, code)
);

CREATE INDEX idx_customers_company ON customers(company_id);
CREATE INDEX idx_customers_tax_id ON customers(company_id, tax_identifier);
```

**PriceTable**
```sql
CREATE TABLE price_tables (
    id UUID PRIMARY KEY,
    company_id UUID NOT NULL,
    code VARCHAR(20) NOT NULL,
    name VARCHAR(255) NOT NULL,
    valid_from DATE NOT NULL,
    valid_to DATE,
    active BOOLEAN NOT NULL DEFAULT true,
    version INTEGER NOT NULL DEFAULT 0,
    created_at TIMESTAMP NOT NULL,
    created_by UUID,
    updated_at TIMESTAMP NOT NULL,
    updated_by UUID,
    UNIQUE (company_id, code)
);
```

**SalesRepresentative**
```sql
CREATE TABLE sales_representatives (
    id UUID PRIMARY KEY,
    company_id UUID NOT NULL,
    code VARCHAR(20) NOT NULL,
    name VARCHAR(255) NOT NULL,
    commission_rate DECIMAL(5,2),
    commission_type VARCHAR(20), -- SALES_VALUE, PROFIT
    only_paid BOOLEAN NOT NULL DEFAULT false,
    active BOOLEAN NOT NULL DEFAULT true,
    version INTEGER NOT NULL DEFAULT 0,
    created_at TIMESTAMP NOT NULL,
    created_by UUID,
    updated_at TIMESTAMP NOT NULL,
    updated_by UUID,
    UNIQUE (company_id, code)
);
```


### Catalog Module Entities

**Item**
```sql
CREATE TABLE items (
    id UUID PRIMARY KEY,
    company_id UUID NOT NULL,
    sku VARCHAR(50) NOT NULL,
    name VARCHAR(255) NOT NULL,
    type VARCHAR(20) NOT NULL, -- PRODUCT, SERVICE
    base_unit VARCHAR(10) NOT NULL,
    minimum_stock DECIMAL(15,3),
    maximum_stock DECIMAL(15,3),
    allow_negative_stock BOOLEAN NOT NULL DEFAULT false,
    active BOOLEAN NOT NULL DEFAULT true,
    version INTEGER NOT NULL DEFAULT 0,
    created_at TIMESTAMP NOT NULL,
    created_by UUID,
    updated_at TIMESTAMP NOT NULL,
    updated_by UUID,
    UNIQUE (company_id, sku)
);

CREATE INDEX idx_items_company ON items(company_id);
CREATE INDEX idx_items_type ON items(company_id, type);
```

**StockBalance**
```sql
CREATE TABLE stock_balances (
    id UUID PRIMARY KEY,
    company_id UUID NOT NULL,
    item_id UUID NOT NULL REFERENCES items(id),
    warehouse_id UUID NOT NULL,
    quantity_on_hand DECIMAL(15,3) NOT NULL DEFAULT 0,
    quantity_reserved DECIMAL(15,3) NOT NULL DEFAULT 0,
    quantity_pre_reserved DECIMAL(15,3) NOT NULL DEFAULT 0,
    version INTEGER NOT NULL DEFAULT 0,
    updated_at TIMESTAMP NOT NULL,
    updated_by UUID,
    UNIQUE (company_id, item_id, warehouse_id)
);

CREATE INDEX idx_stock_balances_item ON stock_balances(company_id, item_id);
CREATE INDEX idx_stock_balances_warehouse ON stock_balances(company_id, warehouse_id);
```

**StockMovement**
```sql
CREATE TABLE stock_movements (
    id UUID PRIMARY KEY,
    company_id UUID NOT NULL,
    item_id UUID NOT NULL REFERENCES items(id),
    warehouse_id UUID NOT NULL,
    movement_type VARCHAR(30) NOT NULL, -- RECEIPT, ISSUE, ADJUSTMENT, TRANSFER, INVENTORY_ADJUSTMENT
    quantity DECIMAL(15,3) NOT NULL,
    unit_cost DECIMAL(15,2),
    reference_doc_type VARCHAR(50),
    reference_doc_id UUID,
    movement_date TIMESTAMP NOT NULL,
    created_at TIMESTAMP NOT NULL,
    created_by UUID
);

CREATE INDEX idx_stock_movements_item ON stock_movements(company_id, item_id);
CREATE INDEX idx_stock_movements_date ON stock_movements(company_id, movement_date);
CREATE INDEX idx_stock_movements_ref ON stock_movements(reference_doc_type, reference_doc_id);
```

**StockReservation**
```sql
CREATE TABLE stock_reservations (
    id UUID PRIMARY KEY,
    company_id UUID NOT NULL,
    item_id UUID NOT NULL REFERENCES items(id),
    warehouse_id UUID NOT NULL,
    quantity DECIMAL(15,3) NOT NULL,
    status VARCHAR(20) NOT NULL, -- ACTIVE, RELEASED, CONSUMED
    reference_doc_type VARCHAR(50) NOT NULL,
    reference_doc_id UUID NOT NULL,
    version INTEGER NOT NULL DEFAULT 0,
    created_at TIMESTAMP NOT NULL,
    created_by UUID,
    updated_at TIMESTAMP NOT NULL,
    updated_by UUID
);

CREATE INDEX idx_stock_reservations_item ON stock_reservations(company_id, item_id);
CREATE INDEX idx_stock_reservations_ref ON stock_reservations(reference_doc_type, reference_doc_id);
```


### Sales Module Entities

**SalesDocumentType**
```sql
CREATE TABLE sales_document_types (
    id UUID PRIMARY KEY,
    company_id UUID NOT NULL,
    code VARCHAR(20) NOT NULL,
    name VARCHAR(255) NOT NULL,
    has_stock_effect BOOLEAN NOT NULL DEFAULT false,
    has_ar_effect BOOLEAN NOT NULL DEFAULT false,
    has_treasury_effect BOOLEAN NOT NULL DEFAULT false,
    version INTEGER NOT NULL DEFAULT 0,
    created_at TIMESTAMP NOT NULL,
    created_by UUID,
    UNIQUE (company_id, code)
);
```

**SalesDocument**
```sql
CREATE TABLE sales_documents (
    id UUID PRIMARY KEY,
    company_id UUID NOT NULL,
    document_type_id UUID NOT NULL REFERENCES sales_document_types(id),
    document_number VARCHAR(50) NOT NULL,
    customer_id UUID NOT NULL REFERENCES customers(id),
    sales_rep_id UUID REFERENCES sales_representatives(id),
    document_date DATE NOT NULL,
    currency VARCHAR(3) NOT NULL DEFAULT 'EUR',
    status VARCHAR(20) NOT NULL, -- DRAFT, ISSUED, CERTIFIED, CANCELLED
    subtotal DECIMAL(15,2) NOT NULL,
    tax_total DECIMAL(15,2) NOT NULL,
    total_amount DECIMAL(15,2) NOT NULL,
    certification_hash VARCHAR(64),
    certified_at TIMESTAMP,
    certified_by UUID,
    version INTEGER NOT NULL DEFAULT 0,
    created_at TIMESTAMP NOT NULL,
    created_by UUID,
    updated_at TIMESTAMP NOT NULL,
    updated_by UUID,
    UNIQUE (company_id, document_type_id, document_number)
);

CREATE INDEX idx_sales_docs_customer ON sales_documents(company_id, customer_id);
CREATE INDEX idx_sales_docs_date ON sales_documents(company_id, document_date);
CREATE INDEX idx_sales_docs_status ON sales_documents(company_id, status);
```

**SalesDocumentLine**
```sql
CREATE TABLE sales_document_lines (
    id UUID PRIMARY KEY,
    sales_document_id UUID NOT NULL REFERENCES sales_documents(id) ON DELETE CASCADE,
    line_number INTEGER NOT NULL,
    item_id UUID REFERENCES items(id),
    description VARCHAR(500) NOT NULL,
    quantity DECIMAL(15,3) NOT NULL,
    unit_price DECIMAL(15,2) NOT NULL,
    discount_percent DECIMAL(5,2) NOT NULL DEFAULT 0,
    vat_rate DECIMAL(5,2) NOT NULL,
    line_total DECIMAL(15,2) NOT NULL,
    created_at TIMESTAMP NOT NULL,
    UNIQUE (sales_document_id, line_number)
);

CREATE INDEX idx_sales_lines_doc ON sales_document_lines(sales_document_id);
```

**MultibancoReference** (optional)
```sql
CREATE TABLE multibanco_references (
    id UUID PRIMARY KEY,
    company_id UUID NOT NULL,
    sales_document_id UUID NOT NULL REFERENCES sales_documents(id),
    entity VARCHAR(5) NOT NULL,
    reference VARCHAR(9) NOT NULL,
    amount DECIMAL(15,2) NOT NULL,
    status VARCHAR(20) NOT NULL, -- PENDING, PAID, EXPIRED
    created_at TIMESTAMP NOT NULL,
    UNIQUE (entity, reference)
);
```


### Purchasing Module Entities

**Supplier**
```sql
CREATE TABLE suppliers (
    id UUID PRIMARY KEY,
    company_id UUID NOT NULL,
    code VARCHAR(20) NOT NULL,
    name VARCHAR(255) NOT NULL,
    tax_identifier VARCHAR(20) NOT NULL,
    payment_terms VARCHAR(50),
    active BOOLEAN NOT NULL DEFAULT true,
    version INTEGER NOT NULL DEFAULT 0,
    created_at TIMESTAMP NOT NULL,
    created_by UUID,
    updated_at TIMESTAMP NOT NULL,
    updated_by UUID,
    UNIQUE (company_id, code)
);

CREATE INDEX idx_suppliers_company ON suppliers(company_id);
CREATE INDEX idx_suppliers_tax_id ON suppliers(company_id, tax_identifier);
```

**PurchaseOrder**
```sql
CREATE TABLE purchase_orders (
    id UUID PRIMARY KEY,
    company_id UUID NOT NULL,
    order_number VARCHAR(50) NOT NULL,
    supplier_id UUID NOT NULL REFERENCES suppliers(id),
    order_date DATE NOT NULL,
    status VARCHAR(20) NOT NULL, -- DRAFT, SENT, RECEIVED, CLOSED
    total_amount DECIMAL(15,2) NOT NULL,
    version INTEGER NOT NULL DEFAULT 0,
    created_at TIMESTAMP NOT NULL,
    created_by UUID,
    updated_at TIMESTAMP NOT NULL,
    updated_by UUID,
    UNIQUE (company_id, order_number)
);

CREATE INDEX idx_purchase_orders_supplier ON purchase_orders(company_id, supplier_id);
CREATE INDEX idx_purchase_orders_date ON purchase_orders(company_id, order_date);
```

**PurchaseOrderLine**
```sql
CREATE TABLE purchase_order_lines (
    id UUID PRIMARY KEY,
    purchase_order_id UUID NOT NULL REFERENCES purchase_orders(id) ON DELETE CASCADE,
    line_number INTEGER NOT NULL,
    item_id UUID NOT NULL REFERENCES items(id),
    quantity DECIMAL(15,3) NOT NULL,
    unit_price DECIMAL(15,2) NOT NULL,
    quantity_received DECIMAL(15,3) NOT NULL DEFAULT 0,
    UNIQUE (purchase_order_id, line_number)
);
```

**PurchaseInvoice**
```sql
CREATE TABLE purchase_invoices (
    id UUID PRIMARY KEY,
    company_id UUID NOT NULL,
    supplier_id UUID NOT NULL REFERENCES suppliers(id),
    invoice_number VARCHAR(50) NOT NULL,
    invoice_date DATE NOT NULL,
    status VARCHAR(20) NOT NULL, -- DRAFT, POSTED, PAID
    subtotal DECIMAL(15,2) NOT NULL,
    tax_total DECIMAL(15,2) NOT NULL,
    withholding_tax DECIMAL(15,2) NOT NULL DEFAULT 0,
    total_amount DECIMAL(15,2) NOT NULL,
    version INTEGER NOT NULL DEFAULT 0,
    created_at TIMESTAMP NOT NULL,
    created_by UUID,
    updated_at TIMESTAMP NOT NULL,
    updated_by UUID,
    UNIQUE (company_id, supplier_id, invoice_number)
);

CREATE INDEX idx_purchase_invoices_supplier ON purchase_invoices(company_id, supplier_id);
CREATE INDEX idx_purchase_invoices_date ON purchase_invoices(company_id, invoice_date);
```

**PurchaseInvoiceLine**
```sql
CREATE TABLE purchase_invoice_lines (
    id UUID PRIMARY KEY,
    purchase_invoice_id UUID NOT NULL REFERENCES purchase_invoices(id) ON DELETE CASCADE,
    line_number INTEGER NOT NULL,
    item_id UUID REFERENCES items(id),
    description VARCHAR(500) NOT NULL,
    quantity DECIMAL(15,3) NOT NULL,
    unit_cost DECIMAL(15,2) NOT NULL,
    extra_cost DECIMAL(15,2) NOT NULL DEFAULT 0,
    UNIQUE (purchase_invoice_id, line_number)
);
```


### ARAP Module Entities

**LedgerEntry**
```sql
CREATE TABLE ledger_entries (
    id UUID PRIMARY KEY,
    company_id UUID NOT NULL,
    party_type VARCHAR(20) NOT NULL, -- CUSTOMER, SUPPLIER
    party_id UUID NOT NULL,
    document_type VARCHAR(50) NOT NULL,
    document_id UUID NOT NULL,
    entry_date DATE NOT NULL,
    due_date DATE,
    debit_amount DECIMAL(15,2) NOT NULL DEFAULT 0,
    credit_amount DECIMAL(15,2) NOT NULL DEFAULT 0,
    status VARCHAR(20) NOT NULL, -- OPEN, SETTLED, WRITEOFF
    settlement_id UUID,
    version INTEGER NOT NULL DEFAULT 0,
    created_at TIMESTAMP NOT NULL,
    created_by UUID,
    updated_at TIMESTAMP NOT NULL,
    updated_by UUID
);

CREATE INDEX idx_ledger_entries_party ON ledger_entries(company_id, party_type, party_id);
CREATE INDEX idx_ledger_entries_status ON ledger_entries(company_id, status);
CREATE INDEX idx_ledger_entries_due_date ON ledger_entries(company_id, due_date);
CREATE INDEX idx_ledger_entries_doc ON ledger_entries(document_type, document_id);
```

**Settlement**
```sql
CREATE TABLE settlements (
    id UUID PRIMARY KEY,
    company_id UUID NOT NULL,
    settlement_date DATE NOT NULL,
    settlement_type VARCHAR(20) NOT NULL, -- RECEIPT, PAYMENT, NETTING
    total_amount DECIMAL(15,2) NOT NULL,
    created_at TIMESTAMP NOT NULL,
    created_by UUID
);
```

**SettlementItem**
```sql
CREATE TABLE settlement_items (
    id UUID PRIMARY KEY,
    settlement_id UUID NOT NULL REFERENCES settlements(id) ON DELETE CASCADE,
    ledger_entry_id UUID NOT NULL REFERENCES ledger_entries(id),
    settled_amount DECIMAL(15,2) NOT NULL
);

CREATE INDEX idx_settlement_items_settlement ON settlement_items(settlement_id);
CREATE INDEX idx_settlement_items_ledger ON settlement_items(ledger_entry_id);
```


### Treasury Module Entities

**TreasuryAccount**
```sql
CREATE TABLE treasury_accounts (
    id UUID PRIMARY KEY,
    company_id UUID NOT NULL,
    account_code VARCHAR(20) NOT NULL,
    name VARCHAR(255) NOT NULL,
    account_type VARCHAR(20) NOT NULL, -- CASH, BANK
    balance DECIMAL(15,2) NOT NULL DEFAULT 0,
    iban VARCHAR(34),
    version INTEGER NOT NULL DEFAULT 0,
    created_at TIMESTAMP NOT NULL,
    created_by UUID,
    updated_at TIMESTAMP NOT NULL,
    updated_by UUID,
    UNIQUE (company_id, account_code)
);

CREATE INDEX idx_treasury_accounts_company ON treasury_accounts(company_id);
```

**TreasuryMovement**
```sql
CREATE TABLE treasury_movements (
    id UUID PRIMARY KEY,
    company_id UUID NOT NULL,
    account_id UUID NOT NULL REFERENCES treasury_accounts(id),
    movement_date DATE NOT NULL,
    movement_type VARCHAR(30) NOT NULL, -- RECEIPT, PAYMENT, TRANSFER, BANK_CHARGE, INTEREST
    amount DECIMAL(15,2) NOT NULL,
    reference_type VARCHAR(50),
    reference_id UUID,
    description VARCHAR(500),
    created_at TIMESTAMP NOT NULL,
    created_by UUID
);

CREATE INDEX idx_treasury_movements_account ON treasury_movements(company_id, account_id);
CREATE INDEX idx_treasury_movements_date ON treasury_movements(company_id, movement_date);
CREATE INDEX idx_treasury_movements_ref ON treasury_movements(reference_type, reference_id);
```

**ForecastMovement**
```sql
CREATE TABLE forecast_movements (
    id UUID PRIMARY KEY,
    company_id UUID NOT NULL,
    expected_date DATE NOT NULL,
    amount DECIMAL(15,2) NOT NULL,
    direction VARCHAR(10) NOT NULL, -- RECEIPT, PAYMENT
    source_type VARCHAR(50) NOT NULL,
    source_id UUID NOT NULL,
    status VARCHAR(20) NOT NULL, -- PLANNED, REALIZED, OVERDUE
    realized_at TIMESTAMP,
    version INTEGER NOT NULL DEFAULT 0,
    created_at TIMESTAMP NOT NULL,
    updated_at TIMESTAMP NOT NULL
);

CREATE INDEX idx_forecast_movements_company ON forecast_movements(company_id);
CREATE INDEX idx_forecast_movements_date ON forecast_movements(company_id, expected_date);
CREATE INDEX idx_forecast_movements_source ON forecast_movements(source_type, source_id);
CREATE INDEX idx_forecast_movements_status ON forecast_movements(company_id, status);
```

**TreasuryBudget** (Phase 2)
```sql
CREATE TABLE treasury_budgets (
    id UUID PRIMARY KEY,
    company_id UUID NOT NULL,
    year INTEGER NOT NULL,
    version INTEGER NOT NULL DEFAULT 0,
    created_at TIMESTAMP NOT NULL,
    created_by UUID,
    UNIQUE (company_id, year)
);
```

**TreasuryBudgetLine** (Phase 2)
```sql
CREATE TABLE treasury_budget_lines (
    id UUID PRIMARY KEY,
    budget_id UUID NOT NULL REFERENCES treasury_budgets(id) ON DELETE CASCADE,
    rubric_code VARCHAR(20) NOT NULL,
    month INTEGER NOT NULL, -- 1-12
    amount DECIMAL(15,2) NOT NULL,
    UNIQUE (budget_id, rubric_code, month)
);
```


## Correctness Properties

A property is a characteristic or behavior that should hold true across all valid executions of a system—essentially, a formal statement about what the system should do. Properties serve as the bridge between human-readable specifications and machine-verifiable correctness guarantees.

### Property Reflection

After analyzing all acceptance criteria, I identified the following redundancies to eliminate:

- **1.4 is redundant with 1.3**: Both test company data isolation; 1.3 covers the positive case (filtering by company) which implies 1.4 (preventing cross-company access)
- **2.8 is redundant with 2.7**: Token validation covers both invalid and expired tokens
- **3.4 is redundant with 3.3**: Permission denial is the inverse of permission verification
- **13.2 is redundant with 12.9**: Immutability of certified documents is already covered
- **18.3 is redundant with 18.2**: Stock movements automatically update balances
- **21.4 is redundant with 13.4**: AR ledger creation from sales certification is already covered
- **23.1 is redundant with 21.5**: Credit entry creation from receipt is already covered
- **23.3 is part of 23.2**: Settlement includes status updates
- **28.3-28.6 are redundant**: Forecast creation and realization already covered by sales/purchase/receipt/payment properties
- **41.3 and 41.5 are part of 41.2**: Audit field population includes user and timestamp
- **42.4 is part of 42.3**: Error message is part of rejection behavior
- **43.x are covered by operation-specific properties**: Transactional integrity tested by individual operations
- **44.5 is part of validation properties**: HTTP 400 response is part of validation failure
- **49.x are covered by operation-specific properties**: Event handling tested by operations that publish events

After eliminating redundancies, the following properties provide unique validation value:


### Property 1: Multi-Company Data Isolation

*For any* business data query, all returned results should only include entities belonging to the active company identifier from the user's session context.

**Validates: Requirements 1.2, 1.3**

### Property 2: JWT Access Token Expiration

*For any* successful authentication with valid credentials, the issued JWT access token should contain an expiration claim set to 15 minutes from issuance time.

**Validates: Requirements 2.1**

### Property 3: Refresh Token Expiration

*For any* successful authentication with valid credentials, the issued refresh token should have an expiration set to 7 days from issuance time.

**Validates: Requirements 2.2**

### Property 4: Token Refresh Round-Trip

*For any* valid refresh token, using it to request a new access token should produce a valid JWT access token that can be used to authenticate requests.

**Validates: Requirements 2.3**

### Property 5: Refresh Token Storage Security

*For any* refresh token stored in the database, the stored value should be a cryptographic hash (not plaintext) of the original token.

**Validates: Requirements 2.4**

### Property 6: Revoked Token Rejection

*For any* refresh token that has been revoked, attempts to use it for token refresh should fail with an authentication error.

**Validates: Requirements 2.5**

### Property 7: Protected Endpoint Token Validation

*For any* protected API endpoint, requests with invalid or missing JWT tokens should be rejected with HTTP 401 status.

**Validates: Requirements 2.7**

### Property 8: Permission-Based Access Control

*For any* protected operation requiring a specific permission, users without that permission should be denied access with HTTP 403 status.

**Validates: Requirements 3.3**

### Property 9: Customer Code Uniqueness

*For any* company, attempting to create two customers with the same customer code should result in the second creation failing with a uniqueness constraint violation.

**Validates: Requirements 4.2**

### Property 10: Tax Identifier Format Validation

*For any* customer or supplier creation request with an invalid tax identifier format, the system should reject the request with a validation error.

**Validates: Requirements 4.3, 16.3**

### Property 11: Referenced Customer Deletion Prevention

*For any* customer that is referenced by one or more sales documents, attempts to delete that customer should fail with a referential integrity error.

**Validates: Requirements 4.7**

### Property 12: Price Table Application

*For any* customer with an assigned price table, creating a sales document for that customer should apply prices from the assigned price table.

**Validates: Requirements 5.3**

### Property 13: Expired Price Table Rejection

*For any* price table with a validity period that has expired, attempts to use it in new sales documents should fail with a validation error.

**Validates: Requirements 5.4**

### Property 14: Item SKU Uniqueness

*For any* company, attempting to create two items with the same SKU code should result in the second creation failing with a uniqueness constraint violation.

**Validates: Requirements 7.3**

### Property 15: Referenced Item Deletion Prevention

*For any* item that is referenced by documents or stock movements, attempts to delete that item should fail with a referential integrity error.

**Validates: Requirements 7.6**

### Property 16: Stock Balance Uniqueness Per Item-Warehouse

*For any* item-warehouse combination within a company, there should exist exactly one stock balance record.

**Validates: Requirements 8.2**

### Property 17: Available Quantity Calculation Invariant

*For any* stock balance record, the available quantity should always equal quantity on hand minus quantity reserved.

**Validates: Requirements 8.3**

### Property 18: Stock Movement and Balance Atomicity

*For any* stock movement posting, the movement record creation and corresponding stock balance update should occur atomically in the same transaction (both succeed or both fail).

**Validates: Requirements 8.4**

### Property 19: Negative Stock Allowance

*For any* item with allow_negative_stock flag set to true, stock movements that result in negative quantity on hand should be accepted.

**Validates: Requirements 8.6**

### Property 20: Negative Stock Prevention

*For any* item with allow_negative_stock flag set to false, stock movements that would result in negative quantity on hand should be rejected with a validation error.

**Validates: Requirements 8.7**

### Property 21: Stock Movement Immutability

*For any* posted stock movement, attempts to modify or delete the movement record should fail with an immutability error.

**Validates: Requirements 9.5**

### Property 22: Stock Reservation Increases Reserved Quantity

*For any* stock reservation creation, the quantity_reserved in the corresponding stock balance should increase by the reservation quantity atomically.

**Validates: Requirements 10.3**

### Property 23: Stock Reservation Release Decreases Reserved Quantity

*For any* stock reservation release, the quantity_reserved in the corresponding stock balance should decrease by the reservation quantity atomically.

**Validates: Requirements 10.4**

### Property 24: Stock Reservation Consumption Updates Both Quantities

*For any* stock reservation consumption, both quantity_reserved and quantity_on_hand in the corresponding stock balance should decrease by the reservation quantity atomically.

**Validates: Requirements 10.5**

### Property 25: Stock Reservation Availability Check

*For any* stock reservation attempt, if the requested quantity exceeds the available quantity (on_hand - reserved), the reservation should fail with an insufficient stock error.

**Validates: Requirements 10.6**

### Property 26: Sales Document Number Sequentiality

*For any* two sales documents of the same document type within the same company, the document numbers should be unique and sequential.

**Validates: Requirements 12.3**

### Property 27: Inactive Customer Rejection

*For any* sales document creation request with an inactive customer, the system should reject the request with a validation error.

**Validates: Requirements 12.6**

### Property 28: New Sales Document Draft Status

*For any* newly created sales document, the initial status should be DRAFT.

**Validates: Requirements 12.7**

### Property 29: Draft Document Modification Allowed

*For any* sales document in DRAFT status, modification requests should succeed.

**Validates: Requirements 12.8**

### Property 30: Certified Document Modification Prevention

*For any* sales document in CERTIFIED status, modification requests should fail with an immutability error.

**Validates: Requirements 12.9**

### Property 31: Sales Certification Status Update

*For any* sales document certification, the document status should be updated to CERTIFIED atomically within the certification transaction.

**Validates: Requirements 13.1**

### Property 32: Sales Certification Stock Effects

*For any* sales document with stock effects enabled, certification should create stock issue movements for all product lines atomically in the same transaction.

**Validates: Requirements 13.3**

### Property 33: Sales Certification AR Effects

*For any* sales document with AR effects enabled, certification should create debit ledger entries in the ARAP module atomically in the same transaction.

**Validates: Requirements 13.4**

### Property 34: Sales Certification Treasury Forecast Effects

*For any* sales document with treasury effects enabled and credit payment terms, certification should create forecast receipt movements atomically in the same transaction.

**Validates: Requirements 13.5**

### Property 35: Sales Certification Hash Generation

*For any* certified sales document, a certification hash should be calculated and stored for document integrity verification.

**Validates: Requirements 13.6**

### Property 36: Invalid Sales Document Certification Prevention

*For any* sales document with validation errors (missing required fields, invalid data), certification should fail with a validation error.

**Validates: Requirements 13.7**

### Property 37: Sales Certification Permission Requirement

*For any* user without SALES_DOC_CERTIFY permission, attempts to certify sales documents should fail with HTTP 403 status.

**Validates: Requirements 13.8**

### Property 38: Supplier Code Uniqueness

*For any* company, attempting to create two suppliers with the same supplier code should result in the second creation failing with a uniqueness constraint violation.

**Validates: Requirements 16.2**

### Property 39: Purchase Receipt Stock Effects

*For any* purchase order receipt, stock receipt movements should be created for all product lines atomically in the same transaction.

**Validates: Requirements 18.2**

### Property 40: Purchase Invoice Posting AR Effects

*For any* posted purchase invoice, credit ledger entries should be created in the ARAP module atomically in the same transaction.

**Validates: Requirements 19.4**

### Property 41: Purchase Invoice Posting Treasury Forecast Effects

*For any* posted purchase invoice, forecast payment movements should be created atomically in the same transaction.

**Validates: Requirements 19.5**

### Property 42: Purchase Invoice Unreceived Stock Effects

*For any* purchase invoice with stock items not yet received, posting should create stock receipt movements atomically in the same transaction.

**Validates: Requirements 19.6**

### Property 43: Customer Balance Calculation Invariant

*For any* customer, the calculated balance should always equal the sum of all debit ledger entries minus the sum of all credit ledger entries.

**Validates: Requirements 21.3**

### Property 44: Customer Receipt Credit Entry Creation

*For any* customer receipt processing, a credit ledger entry should be created atomically.

**Validates: Requirements 21.5**

### Property 45: Supplier Balance Calculation Invariant

*For any* supplier, the calculated balance should always equal the sum of all credit ledger entries minus the sum of all debit ledger entries.

**Validates: Requirements 22.2**

### Property 46: Customer Receipt Settlement Atomicity

*For any* customer receipt processing, the specified open debit ledger entries should be settled (status updated to SETTLED) atomically in the same transaction.

**Validates: Requirements 23.2**

### Property 47: Customer Receipt Treasury Effects

*For any* customer receipt processing, a real treasury movement should be created atomically in the same transaction.

**Validates: Requirements 23.4**

### Property 48: Customer Receipt Forecast Realization

*For any* customer receipt processing, related forecast treasury movements should be marked as REALIZED atomically in the same transaction.

**Validates: Requirements 23.5**

### Property 49: Settlement Amount Validation

*For any* settlement operation, the sum of settled amounts should match the sum of the open item amounts being settled.

**Validates: Requirements 23.6**

### Property 50: Receipt Permission Requirement

*For any* user without AR_RECEIPT_ISSUE permission, attempts to process customer receipts should fail with HTTP 403 status.

**Validates: Requirements 23.8**

### Property 51: Treasury Movement Balance Update Atomicity

*For any* treasury movement creation, the movement record and corresponding account balance update should occur atomically in the same transaction.

**Validates: Requirements 27.4**

### Property 52: Treasury Movement Immutability

*For any* posted treasury movement, attempts to modify or delete the movement record should fail with an immutability error.

**Validates: Requirements 27.7**

### Property 53: Treasury Account Balance Calculation Invariant

*For any* treasury account, the calculated balance should always equal the sum of all movement amounts (receipts positive, payments negative).

**Validates: Requirements 27.8**

### Property 54: Treasury Forecast Balance Calculation Invariant

*For any* treasury forecast query, the forecast balance should equal the real balance plus the sum of all planned forecast movements.

**Validates: Requirements 28.7**

### Property 55: Bank Statement Parsing Round-Trip

*For any* valid BankStatement object, parsing it to a file format, then formatting back to a file, then parsing again should produce an equivalent BankStatement object.

**Validates: Requirements 33.4**

### Property 56: Invalid Bank Statement Rejection

*For any* invalid bank statement file (malformed, incorrect format), parsing should fail with a descriptive error message.

**Validates: Requirements 33.2**

### Property 57: Audit Field Population on Creation

*For any* business entity creation, the created_at, created_by, updated_at, and updated_by fields should be automatically populated with current timestamp and authenticated user.

**Validates: Requirements 41.2**

### Property 58: Audit Field Immutability

*For any* business entity, attempts to modify the created_at or created_by fields after creation should fail or be ignored.

**Validates: Requirements 41.4**

### Property 59: Version Field Increment on Update

*For any* entity update operation, the version field should be incremented by 1.

**Validates: Requirements 42.5**

### Property 60: Required Field Validation

*For any* API request missing required fields, the system should reject the request with HTTP 400 status and validation error details.

**Validates: Requirements 44.2**

### Property 61: Field Format Validation

*For any* API request with invalid field formats (email, tax identifier, IBAN), the system should reject the request with HTTP 400 status and validation error details.

**Validates: Requirements 44.3**

### Property 62: Numeric Range Validation

*For any* API request with numeric values outside allowed ranges or constraints, the system should reject the request with HTTP 400 status and validation error details.

**Validates: Requirements 44.4**

### Property 63: Data Normalization Before Storage

*For any* entity with normalizable fields (tax identifiers, email addresses, IBAN codes), the stored values should be in normalized format (uppercase, no spaces, etc.).

**Validates: Requirements 44.6**


## Error Handling

### Global Exception Handler

All REST endpoints use a global exception handler (`@ControllerAdvice`) that translates exceptions to structured error responses:

```json
{
  "timestamp": "2024-01-15T10:30:00Z",
  "status": 400,
  "error": "Bad Request",
  "code": "VALIDATION_ERROR",
  "message": "Customer code must be unique within company",
  "path": "/api/customers"
}
```

### HTTP Status Code Mapping

- **400 Bad Request**: Validation errors, malformed requests, business rule violations
- **401 Unauthorized**: Missing, invalid, or expired authentication tokens
- **403 Forbidden**: Insufficient permissions for requested operation
- **404 Not Found**: Requested resource does not exist
- **409 Conflict**: Optimistic locking conflicts, concurrent modification errors
- **429 Too Many Requests**: Rate limit exceeded
- **500 Internal Server Error**: Unexpected server errors

### Exception Hierarchy

```
BusinessException (base for all business logic errors)
├── ValidationException → 400
├── EntityNotFoundException → 404
├── DuplicateEntityException → 409
├── OptimisticLockException → 409
├── InsufficientPermissionException → 403
├── InsufficientStockException → 400
├── ImmutableEntityException → 400
└── ReferentialIntegrityException → 400

AuthenticationException → 401
AuthorizationException → 403
RateLimitExceededException → 429
```

### Error Logging

- All errors logged with correlation ID for request tracing
- Sensitive data (passwords, tokens, PII) masked in logs
- Stack traces logged for 500 errors only
- Business rule violations logged at INFO level
- Authentication/authorization failures logged at WARN level
- Unexpected errors logged at ERROR level

### Transaction Rollback

All `@Transactional` methods automatically roll back on:
- Any unchecked exception (RuntimeException)
- Explicitly configured checked exceptions (BusinessException)

Critical operations (certification, receipt processing, payment processing) use explicit transaction boundaries with rollback on any exception.


## Testing Strategy

### Dual Testing Approach

The system uses both unit tests and property-based tests for comprehensive coverage:

**Unit Tests**:
- Specific examples demonstrating correct behavior
- Edge cases (empty inputs, boundary values, null handling)
- Error conditions and exception handling
- Integration points between components
- Mock external dependencies (database, events)

**Property-Based Tests**:
- Universal properties that hold for all inputs
- Comprehensive input coverage through randomization
- Invariant validation (balances, calculations, state consistency)
- Round-trip properties (serialization, parsing)
- Transactional integrity verification

Both approaches are complementary: unit tests catch concrete bugs and document expected behavior, while property tests verify general correctness across many inputs.

### Property-Based Testing Configuration

**Library**: Use **jqwik** for Java property-based testing

**Configuration**:
- Minimum 100 iterations per property test (due to randomization)
- Each property test references its design document property via comment tag
- Tag format: `// Feature: erp-system, Property {number}: {property_text}`

**Example Property Test**:
```java
@Property
@Label("Feature: erp-system, Property 17: Available Quantity Calculation Invariant")
void availableQuantityShouldEqualOnHandMinusReserved(
    @ForAll @BigRange(min = "0", max = "10000") BigDecimal onHand,
    @ForAll @BigRange(min = "0", max = "10000") BigDecimal reserved
) {
    StockBalance balance = new StockBalance();
    balance.setQuantityOnHand(onHand);
    balance.setQuantityReserved(reserved);
    
    BigDecimal available = balance.getAvailableQuantity();
    
    assertThat(available).isEqualTo(onHand.subtract(reserved));
}
```

### Test Organization

```
src/test/java/com/erp
├── identity
│   ├── AuthenticationServiceTest.java (unit)
│   ├── JwtTokenProviderTest.java (unit)
│   └── AuthenticationPropertiesTest.java (property)
├── crm
│   ├── CustomerServiceTest.java (unit)
│   └── CustomerPropertiesTest.java (property)
├── catalog
│   ├── StockServiceTest.java (unit)
│   ├── StockMovementTest.java (unit)
│   └── StockPropertiesTest.java (property)
├── sales
│   ├── SalesDocumentServiceTest.java (unit)
│   ├── CertificationServiceTest.java (unit)
│   └── SalesPropertiesTest.java (property)
├── arap
│   ├── LedgerServiceTest.java (unit)
│   ├── ReceiptServiceTest.java (unit)
│   └── ARAPPropertiesTest.java (property)
├── treasury
│   ├── TreasuryMovementServiceTest.java (unit)
│   └── TreasuryPropertiesTest.java (property)
└── modulith
    └── ModulithStructureTest.java (Spring Modulith verification)
```

### Integration Testing

**Testcontainers** for database integration tests:
- PostgreSQL container for repository tests
- Full application context for end-to-end API tests
- Transaction rollback after each test for isolation

**Example Integration Test**:
```java
@SpringBootTest
@Testcontainers
class SalesDocumentCertificationIntegrationTest {
    
    @Container
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:15");
    
    @Test
    void certificationShouldCreateStockMovementsAndLedgerEntries() {
        // Given: draft sales document with stock and AR effects
        // When: certify document
        // Then: verify stock movements created, ledger entries created, all in same transaction
    }
}
```

### Module Boundary Testing

**Spring Modulith Tests** verify architectural constraints:

```java
@ModulithTest
class ModulithStructureTest {
    
    @Test
    void verifiesModularStructure(ApplicationModules modules) {
        modules.verify();
    }
    
    @Test
    void identityModuleShouldHaveNoDependencies(ApplicationModules modules) {
        modules.getModuleByName("identity")
            .verify()
            .assertNoDependencies();
    }
    
    @Test
    void reportingModuleShouldOnlyReadFromOtherModules(ApplicationModules modules) {
        // Verify reporting has no write dependencies
    }
}
```

### Critical Business Flow Tests

Focus integration tests on critical transactional flows:

1. **Sales Document Certification Flow**:
   - Draft → Certified status transition
   - Stock movements created for all product lines
   - AR ledger entries created
   - Treasury forecast movements created
   - All operations atomic (rollback on any failure)

2. **Customer Receipt Processing Flow**:
   - Credit ledger entry created
   - Open items settled
   - Real treasury movement created
   - Forecast movements marked realized
   - All operations atomic

3. **Purchase Invoice Posting Flow**:
   - Credit ledger entries created
   - Treasury forecast movements created
   - Stock receipts created (if applicable)
   - All operations atomic

4. **Concurrent Modification Scenarios**:
   - Two users updating same stock balance
   - Two users certifying documents simultaneously
   - Optimistic locking prevents data corruption

### Test Data Generators

Use jqwik arbitraries for generating valid test data:

```java
@Provide
Arbitrary<Customer> customers() {
    return Combinators.combine(
        Arbitraries.strings().alpha().ofLength(10),
        Arbitraries.strings().alpha().ofLength(50),
        taxIdentifiers(),
        Arbitraries.defaultFor(UUID.class)
    ).as((code, name, taxId, companyId) -> {
        Customer customer = new Customer();
        customer.setCode(code);
        customer.setName(name);
        customer.setTaxIdentifier(taxId);
        customer.setCompanyId(companyId);
        customer.setActive(true);
        return customer;
    });
}
```

### Performance Testing

While not part of unit/property tests, critical operations should be performance tested:
- Sales certification: < 500ms for document with 50 lines
- Receipt processing: < 300ms for settlement of 10 open items
- Stock balance queries: < 100ms for 1000 items
- Report generation: < 2s for 10,000 records

### Test Coverage Goals

- Line coverage: > 80% for service layer
- Branch coverage: > 75% for business logic
- Property test coverage: All 63 correctness properties implemented
- Integration test coverage: All critical transactional flows


## Database Migration Strategy

### Flyway Configuration

**Migration File Naming**: `V{version}__{description}.sql`
- Example: `V001__create_identity_tables.sql`
- Example: `V002__create_crm_tables.sql`

**Migration Organization**:
```
src/main/resources/db/migration/
├── V001__create_identity_tables.sql
├── V002__create_crm_tables.sql
├── V003__create_catalog_tables.sql
├── V004__create_sales_tables.sql
├── V005__create_purchasing_tables.sql
├── V006__create_arap_tables.sql
├── V007__create_treasury_tables.sql
├── V008__create_indexes.sql
├── V009__insert_default_permissions.sql
└── V010__insert_default_roles.sql
```

**Migration Principles**:
1. **Never modify existing migrations**: Once applied, migrations are immutable
2. **Always add new migrations**: Schema changes require new migration files
3. **Include rollback scripts**: Document rollback procedures in comments
4. **Test migrations**: Verify migrations on clean database and with existing data
5. **Data migrations**: Separate data migrations from schema migrations when possible

**Baseline Strategy**:
- Production: Start from V001 with full schema
- Development: Use Flyway clean for fresh starts
- Testing: Testcontainers start with empty database, apply all migrations

### Schema Evolution Examples

**Adding a new column** (V011):
```sql
-- V011__add_customer_credit_limit.sql
ALTER TABLE customers ADD COLUMN credit_limit DECIMAL(15,2);
UPDATE customers SET credit_limit = 10000.00 WHERE credit_limit IS NULL;
ALTER TABLE customers ALTER COLUMN credit_limit SET NOT NULL;
ALTER TABLE customers ALTER COLUMN credit_limit SET DEFAULT 10000.00;
```

**Adding a new table** (V012):
```sql
-- V012__create_customer_contacts.sql
CREATE TABLE customer_contacts (
    id UUID PRIMARY KEY,
    customer_id UUID NOT NULL REFERENCES customers(id),
    name VARCHAR(255) NOT NULL,
    email VARCHAR(255),
    phone VARCHAR(20),
    created_at TIMESTAMP NOT NULL,
    created_by UUID
);

CREATE INDEX idx_customer_contacts_customer ON customer_contacts(customer_id);
```

**Data migration** (V013):
```sql
-- V013__migrate_legacy_payment_terms.sql
UPDATE customers 
SET payment_terms = 'NET_30' 
WHERE payment_terms = '30_DAYS';

UPDATE customers 
SET payment_terms = 'NET_60' 
WHERE payment_terms = '60_DAYS';
```


## Security Architecture

### Authentication Flow

```mermaid
sequenceDiagram
    participant Client
    participant API
    participant AuthService
    participant JwtProvider
    participant Database
    
    Client->>API: POST /api/auth/login {username, password}
    API->>AuthService: authenticate(credentials)
    AuthService->>Database: findUserByUsername()
    Database-->>AuthService: User entity
    AuthService->>AuthService: verifyPassword(BCrypt)
    AuthService->>JwtProvider: generateAccessToken(user)
    JwtProvider-->>AuthService: JWT (15min expiry)
    AuthService->>JwtProvider: generateRefreshToken(user)
    JwtProvider-->>AuthService: Refresh token (7day expiry)
    AuthService->>Database: saveRefreshToken(hashed)
    AuthService-->>API: {accessToken, refreshToken}
    API-->>Client: 200 OK {accessToken, refreshToken}
```

### Authorization Flow

```mermaid
sequenceDiagram
    participant Client
    participant SecurityFilter
    participant JwtProvider
    participant PermissionService
    participant Controller
    
    Client->>SecurityFilter: Request with Authorization header
    SecurityFilter->>JwtProvider: validateToken(jwt)
    JwtProvider-->>SecurityFilter: Valid + User claims
    SecurityFilter->>SecurityFilter: Set SecurityContext
    SecurityFilter->>Controller: Forward request
    Controller->>PermissionService: checkPermission(user, operation)
    PermissionService-->>Controller: Authorized/Denied
    alt Authorized
        Controller-->>Client: 200 OK with response
    else Denied
        Controller-->>Client: 403 Forbidden
    end
```

### JWT Token Structure

**Access Token Claims**:
```json
{
  "sub": "user-uuid",
  "username": "john.doe",
  "email": "john.doe@example.com",
  "companies": ["company-uuid-1", "company-uuid-2"],
  "roles": ["SALES_OPERATOR", "WAREHOUSE_MANAGER"],
  "iat": 1705320000,
  "exp": 1705320900
}
```

**Refresh Token**:
- Opaque random token (UUID)
- Hashed with BCrypt before storage
- Associated with user ID and expiration in database
- Single-use (optional): Rotate on each refresh

### Password Security

- **Hashing**: BCrypt with strength 12
- **Minimum requirements**: 8 characters, mix of letters and numbers
- **Password reset**: Time-limited tokens (1 hour expiry)
- **Brute force protection**: Rate limiting on login endpoint (5 attempts/minute)

### Company Context Security

**Company Selection**:
1. User authenticates and receives token with accessible companies
2. Client selects active company via header: `X-Company-Id: {uuid}`
3. Security filter validates company ID is in user's accessible companies
4. Company context stored in ThreadLocal for request duration
5. All repository queries automatically filtered by company ID

**Company Context Enforcement**:
```java
@Component
public class CompanyContextFilter extends OncePerRequestFilter {
    
    @Override
    protected void doFilterInternal(HttpServletRequest request, 
                                   HttpServletResponse response, 
                                   FilterChain filterChain) {
        String companyId = request.getHeader("X-Company-Id");
        
        if (companyId != null) {
            // Validate user has access to this company
            if (!currentUser.hasAccessToCompany(companyId)) {
                throw new ForbiddenException("No access to company");
            }
            
            CompanyContext.setCurrentCompany(UUID.fromString(companyId));
        }
        
        try {
            filterChain.doFilter(request, response);
        } finally {
            CompanyContext.clear();
        }
    }
}
```

### API Security Configuration

**Public Endpoints** (no authentication):
- `POST /api/auth/login`
- `POST /api/auth/refresh`
- `GET /api/health`

**Protected Endpoints** (authentication required):
- All other `/api/**` endpoints

**Permission-Protected Endpoints**:
- `POST /api/sales/documents/{id}/certify` → `SALES_DOC_CERTIFY`
- `POST /api/arap/receipts` → `AR_RECEIPT_ISSUE`
- `POST /api/arap/payments` → `AP_PAYMENT_ISSUE`
- `POST /api/treasury/reconcile` → `TREASURY_RECONCILE`
- `POST /api/reports/saft/export` → `COMPLIANCE_SAFT_EXPORT`

### Rate Limiting

**Configuration**:
- Authentication endpoints: 5 requests/minute per IP
- Certification endpoints: 20 requests/minute per user
- Import endpoints: 10 requests/minute per user
- Export endpoints: 5 requests/minute per user
- Default: 100 requests/minute per user

**Implementation**: Use Bucket4j with in-memory token bucket

### CORS Configuration

**Allowed Origins**: Configurable via `application.yml`
**Allowed Methods**: GET, POST, PUT, DELETE
**Allowed Headers**: Authorization, Content-Type, X-Company-Id
**Exposed Headers**: Location, X-Total-Count
**Max Age**: 3600 seconds

### Audit Logging

**Security Events Logged**:
- Successful/failed login attempts
- Token refresh operations
- Permission denied events
- Company context switches
- Critical operation executions (certification, receipts, payments)

**Log Format**:
```
[SECURITY] 2024-01-15T10:30:00Z | LOGIN_SUCCESS | user=john.doe | ip=192.168.1.100
[SECURITY] 2024-01-15T10:30:15Z | PERMISSION_DENIED | user=john.doe | operation=SALES_DOC_CERTIFY
[SECURITY] 2024-01-15T10:31:00Z | COMPANY_SWITCH | user=john.doe | from=company-1 | to=company-2
```


## Configuration Management

### Application Configuration

**application.yml** (base configuration):
```yaml
spring:
  application:
    name: erp-system
  
  datasource:
    url: ${DATABASE_URL:jdbc:postgresql://localhost:5432/erp}
    username: ${DATABASE_USERNAME:erp_user}
    password: ${DATABASE_PASSWORD:changeme}
    hikari:
      maximum-pool-size: 20
      minimum-idle: 5
      connection-timeout: 30000
  
  jpa:
    hibernate:
      ddl-auto: validate
    properties:
      hibernate:
        dialect: org.hibernate.dialect.PostgreSQLDialect
        format_sql: true
    show-sql: false
  
  flyway:
    enabled: true
    baseline-on-migrate: true
    locations: classpath:db/migration

security:
  jwt:
    secret: ${JWT_SECRET:changeme-use-strong-secret-in-production}
    access-token-expiration: 900000  # 15 minutes in ms
    refresh-token-expiration: 604800000  # 7 days in ms

cors:
  allowed-origins: ${CORS_ORIGINS:http://localhost:3000}
  allowed-methods: GET,POST,PUT,DELETE
  allowed-headers: Authorization,Content-Type,X-Company-Id

rate-limit:
  auth-endpoint: 5
  certification-endpoint: 20
  import-endpoint: 10
  export-endpoint: 5
  default: 100
```

**application-dev.yml** (development):
```yaml
spring:
  jpa:
    show-sql: true
  
logging:
  level:
    com.erp: DEBUG
    org.hibernate.SQL: DEBUG
```

**application-prod.yml** (production):
```yaml
spring:
  jpa:
    show-sql: false

logging:
  level:
    com.erp: INFO
    org.hibernate.SQL: WARN
```

### Environment Variables

**Required**:
- `DATABASE_URL`: PostgreSQL connection string
- `DATABASE_USERNAME`: Database user
- `DATABASE_PASSWORD`: Database password
- `JWT_SECRET`: Strong secret for JWT signing (min 256 bits)

**Optional**:
- `CORS_ORIGINS`: Comma-separated list of allowed origins
- `RATE_LIMIT_*`: Override default rate limits
- `LOG_LEVEL`: Override logging level

### Feature Flags

For Phase 2 and Phase 3 features:

```yaml
features:
  multibanco:
    enabled: ${FEATURE_MULTIBANCO:false}
  saft-export:
    enabled: ${FEATURE_SAFT_EXPORT:false}
  bank-reconciliation:
    enabled: ${FEATURE_BANK_RECONCILIATION:false}
  direct-debit:
    enabled: ${FEATURE_DIRECT_DEBIT:false}
```


## Extension Points for Future Phases

### Phase 2 Extensions

**Treasury Enhancements**:
- Budget treasury management with variance reporting
- Cheque portfolio management (received, deposited, cleared, bounced)
- Bank deposit slip creation and tracking
- Bank statement import with file parsing
- Bank reconciliation with automatic/manual matching

**Compliance**:
- SAF-T export for Portuguese tax authority
- XML generation and validation
- Audit trail export

**Extension Points**:
- `TreasuryBudgetService`: Budget CRUD and variance calculations
- `ChequeService`: Cheque lifecycle management
- `BankStatementParser`: Pluggable parser interface for different bank formats
- `ReconciliationService`: Matching algorithms and reconciliation workflows
- `SAFTExportService`: XML generation from business entities

### Phase 3 Extensions

**Advanced Treasury**:
- Direct debit file generation (SEPA format)
- Payment batch processing
- Multi-currency support with exchange rates

**Advanced Purchasing**:
- Purchase approval workflows with multiple approval levels
- Supplier performance tracking
- Purchase requisitions

**Advanced Sales**:
- Sales quotations and order management
- Delivery note generation
- Credit note and debit note processing
- Sales commission calculation and payment

**Extension Points**:
- `DirectDebitService`: SEPA file generation
- `CurrencyService`: Exchange rate management and conversion
- `ApprovalWorkflowService`: Configurable approval chains
- `QuotationService`: Quote-to-order conversion
- `CommissionService`: Commission calculation engine

### Architectural Extension Points

**Event-Driven Extensions**:
All critical operations publish events that can be consumed by future modules:
- `SalesDocumentCertifiedEvent` → Commission calculation, analytics
- `ReceiptIssuedEvent` → Customer credit limit updates, notifications
- `StockMovementPostedEvent` → Reorder point triggers, analytics
- `LedgerEntryCreatedEvent` → Credit control, dunning processes

**Module Addition**:
New modules can be added following Spring Modulith conventions:
1. Create new package under `com.erp.{module}`
2. Define module dependencies in `package-info.java`
3. Publish/subscribe to application events for integration
4. Add Modulith tests to verify boundaries

**API Versioning**:
Future API changes use URL versioning:
- Current: `/api/customers`
- Version 2: `/api/v2/customers`
- Maintain backward compatibility for at least 2 versions

**Database Extensions**:
- New tables via Flyway migrations
- Avoid modifying existing table structures (add new columns instead)
- Use database views for complex reporting queries
- Consider partitioning for high-volume tables (ledger_entries, stock_movements)

### Integration Points

**External System Integration**:
- REST API for external consumption (already provided)
- Webhook support for event notifications (future)
- Batch import/export via CSV/XLSX (partially implemented)
- Message queue integration for async processing (future)

**Reporting Extensions**:
- Custom report builder (future)
- Dashboard widgets (future)
- Real-time analytics (future)
- BI tool integration via read-only database replica


## Implementation Priorities

### Phase 1 MVP - Critical Path

**Sprint 1: Foundation** (2 weeks)
1. Project setup with Spring Boot, Spring Modulith, PostgreSQL
2. Database schema (Flyway migrations V001-V007)
3. Identity module: Authentication, JWT, roles, permissions
4. Global exception handler and error responses
5. Multi-company context infrastructure

**Sprint 2: Master Data** (2 weeks)
1. CRM module: Customers, price tables, sales representatives
2. Catalog module: Items, stock balances
3. Purchasing module: Suppliers
4. Basic CRUD operations and validation
5. Module boundary tests

**Sprint 3: Stock Management** (2 weeks)
1. Stock movements (receipt, issue, adjustment)
2. Stock reservations (create, release, consume)
3. Stock balance updates with optimistic locking
4. Transactional integrity tests
5. Property-based tests for stock invariants

**Sprint 4: Sales Core** (3 weeks)
1. Sales document types and configuration
2. Sales document CRUD (draft status)
3. Sales document certification with transactional integrity
4. Stock effects integration
5. Event-driven architecture setup

**Sprint 5: Financial Core** (3 weeks)
1. ARAP module: Ledger entries
2. Customer receipt processing with settlement
3. Supplier payment processing with settlement
4. Treasury module: Accounts and real movements
5. Forecast treasury movements
6. Integration tests for critical flows

**Sprint 6: Purchasing & Reporting** (2 weeks)
1. Purchase orders and receipts
2. Purchase invoice posting
3. Basic reporting: Sales, stock shortage, AR aging
4. Treasury position reports
5. CSV/XLSX export

**Sprint 7: Polish & Testing** (2 weeks)
1. Complete property-based test suite (63 properties)
2. Integration tests for all critical flows
3. Performance testing and optimization
4. Security hardening and rate limiting
5. Documentation and deployment guides

**Total Phase 1 Duration**: 16 weeks (4 months)

### Phase 2 Priorities (Future)

1. Treasury budget management
2. Bank statement import and reconciliation
3. Cheque portfolio management
4. SAF-T export for compliance
5. Enhanced reporting and dashboards

### Phase 3 Priorities (Future)

1. Direct debit export
2. Multi-currency support
3. Advanced approval workflows
4. Sales quotations and commissions
5. Advanced analytics

## Document Status

This design document represents the complete technical specification for Phase 1 MVP of the ERP system. The design follows the requirements specified in `requirements.md` and provides:

- Clear modular architecture with enforced boundaries
- Comprehensive data models with PostgreSQL schemas
- Detailed API design for all modules
- Security architecture with JWT authentication
- Transaction boundaries for critical operations
- Event-driven integration between modules
- Database migration strategy with Flyway
- 63 correctness properties for property-based testing
- Testing strategy with unit and property tests
- Configuration management and deployment guidance
- Extension points for Phase 2 and Phase 3

The design prioritizes simplicity, maintainability, and transactional correctness. All critical business flows (sales certification, receipt processing, payment processing) are designed to execute atomically with proper error handling and rollback.

Implementation should follow the sprint plan outlined above, with continuous integration testing and property-based test development alongside feature implementation.

