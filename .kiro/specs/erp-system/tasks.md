# Implementation Plan: ERP System

## Overview

This implementation plan breaks down the ERP system into 7 sprints over 16 weeks, following the modular monolith architecture with Spring Boot, Spring Modulith, and PostgreSQL. Each sprint builds incrementally on previous work, with continuous testing and validation.

The system manages commercial and financial operations including customers, suppliers, sales, purchasing, stock, invoicing, accounts receivable/payable, and treasury operations across multiple companies.

## Sprint 1: Foundation & Identity (2 weeks)

- [ ] 1. Set up project structure and core infrastructure
  - [x] 1.1 Initialize Spring Boot 3.2+ project with Maven
    - Create multi-module project structure with Spring Modulith
    - Configure Java 21 as target version
    - Add dependencies: Spring Boot, Spring Data JPA, PostgreSQL, Flyway, Spring Security, jqwik
    - _Requirements: 46.1, 46.2, 48.1_

  - [x] 1.2 Configure PostgreSQL database connection
    - Set up datasource configuration in application.yml
    - Configure Hikari connection pool (max 20, min 5)
    - Add environment variable support for DATABASE_URL, DATABASE_USERNAME, DATABASE_PASSWORD
    - _Requirements: 46.1_

  - [x] 1.3 Set up Flyway database migration framework
    - Configure Flyway in application.yml with baseline-on-migrate
    - Create db/migration directory structure
    - Add Flyway validation on startup
    - _Requirements: 46.1, 46.2, 46.3, 46.4_

  - [ ]* 1.4 Create Modulith structure verification test
    - Write ModulithStructureTest to verify module boundaries
    - Test that Identity module has no dependencies
    - _Requirements: 48.1, 48.2, 48.9_

- [ ] 2. Create database schema migrations for Identity module
  - [ ] 2.1 Create V001__create_identity_tables.sql migration
    - Create users table with id, username, email, password_hash, active, version, audit fields
    - Create roles table with id, name, description, version, audit fields
    - Create permissions table with id, code, description
    - Create user_roles junction table
    - Create role_permissions junction table
    - Create refresh_tokens table with id, user_id, token_hash, expires_at, revoked
    - Add all necessary indexes
    - _Requirements: 2.1, 2.2, 2.4, 3.1, 3.2, 41.1_

  - [ ] 2.2 Create V009__insert_default_permissions.sql migration
    - Insert default permissions: SALES_DOC_CREATE, SALES_DOC_CERTIFY, STOCK_ADJUST, PURCHASE_APPROVE_PAYMENT, AR_RECEIPT_ISSUE, AP_PAYMENT_ISSUE, TREASURY_RECONCILE, COMPLIANCE_SAFT_EXPORT
    - _Requirements: 3.5_

  - [ ] 2.3 Create V010__insert_default_roles.sql migration
    - Insert default roles: ADMIN, SALES_OPERATOR, WAREHOUSE_MANAGER, FINANCE_OPERATOR
    - Assign appropriate permissions to each role
    - _Requirements: 3.1, 3.2_

- [ ] 3. Implement Identity module entities and repositories
  - [ ] 3.1 Create User entity with JPA annotations
    - Add fields: id (UUID), username, email, passwordHash, active, version, audit fields
    - Add optimistic locking with @Version
    - Add audit field listeners for created_at, created_by, updated_at, updated_by
    - _Requirements: 2.1, 41.1, 42.1_

  - [ ] 3.2 Create Role and Permission entities
    - Create Role entity with id, name, description, version, audit fields
    - Create Permission entity with id, code, description
    - Add many-to-many relationships between User-Role and Role-Permission
    - _Requirements: 3.1, 3.2_

  - [ ] 3.3 Create RefreshToken entity
    - Add fields: id, userId, tokenHash, expiresAt, revoked, createdAt
    - Add index on userId and expiresAt
    - _Requirements: 2.2, 2.4_

  - [ ] 3.4 Create repositories for User, Role, Permission, RefreshToken
    - Extend JpaRepository for each entity
    - Add custom query methods: findByUsername, findByEmail, findActiveRefreshToken
    - _Requirements: 2.1, 2.3, 2.5_

- [ ] 4. Implement JWT authentication infrastructure
  - [ ] 4.1 Create JwtTokenProvider component
    - Implement generateAccessToken with 15-minute expiration
    - Implement generateRefreshToken with 7-day expiration
    - Implement validateToken with signature and expiration checks
    - Add JWT claims: sub, username, email, companies, roles, iat, exp
    - Configure JWT secret from environment variable
    - _Requirements: 2.1, 2.2, 2.3, 2.7_

  - [ ]* 4.2 Write property tests for JWT token generation
    - **Property 2: JWT Access Token Expiration**
    - **Validates: Requirements 2.1**
    - **Property 3: Refresh Token Expiration**
    - **Validates: Requirements 2.2**

  - [ ] 4.3 Create AuthenticationService
    - Implement authenticate method with BCrypt password verification
    - Generate and return access token and refresh token
    - Hash refresh token with BCrypt before storing
    - Implement refreshAccessToken method
    - Implement logout method to revoke refresh token
    - _Requirements: 2.1, 2.2, 2.3, 2.4, 2.5, 2.6_

  - [ ]* 4.4 Write property tests for token refresh and revocation
    - **Property 4: Token Refresh Round-Trip**
    - **Validates: Requirements 2.3**
    - **Property 5: Refresh Token Storage Security**
    - **Validates: Requirements 2.4**
    - **Property 6: Revoked Token Rejection**
    - **Validates: Requirements 2.5**

  - [ ] 4.5 Create JwtAuthenticationFilter
    - Extract JWT from Authorization header
    - Validate token and set SecurityContext
    - Handle invalid/expired tokens with 401 response
    - _Requirements: 2.7, 2.8_

  - [ ]* 4.6 Write property test for protected endpoint validation
    - **Property 7: Protected Endpoint Token Validation**
    - **Validates: Requirements 2.7**

- [ ] 5. Implement role-based access control
  - [ ] 5.1 Create PermissionService
    - Implement checkPermission method to verify user has required permission
    - Load user roles and permissions from database
    - Cache permissions in SecurityContext for request duration
    - _Requirements: 3.3_

  - [ ] 5.2 Create @RequiresPermission annotation
    - Custom annotation to mark methods requiring specific permissions
    - Create aspect to intercept and validate permissions
    - Throw InsufficientPermissionException (403) when permission denied
    - _Requirements: 3.3, 3.4_

  - [ ]* 5.3 Write property test for permission-based access control
    - **Property 8: Permission-Based Access Control**
    - **Validates: Requirements 3.3**

- [ ] 6. Implement multi-company infrastructure
  - [ ] 6.1 Create Company entity and repository
    - Add fields: id (UUID), code, name, active, version, audit fields
    - Create CompanyRepository extending JpaRepository
    - _Requirements: 1.1_

  - [ ] 6.2 Create CompanyContext ThreadLocal holder
    - Store current company ID in ThreadLocal for request scope
    - Provide static methods: setCurrentCompany, getCurrentCompany, clear
    - _Requirements: 1.2, 1.3_

  - [ ] 6.3 Create CompanyContextFilter
    - Extract X-Company-Id header from request
    - Validate user has access to requested company
    - Set CompanyContext for request duration
    - Clear context in finally block
    - _Requirements: 1.2, 1.3, 1.4, 1.5_

  - [ ] 6.4 Create JPA entity listener for company filtering
    - Automatically add company_id predicate to all queries
    - Populate company_id on entity creation from CompanyContext
    - _Requirements: 1.1, 1.3_

  - [ ]* 6.5 Write property test for multi-company data isolation
    - **Property 1: Multi-Company Data Isolation**
    - **Validates: Requirements 1.2, 1.3**

- [ ] 7. Implement global exception handling and error responses
  - [ ] 7.1 Create exception hierarchy
    - Create BusinessException base class
    - Create specific exceptions: ValidationException, EntityNotFoundException, DuplicateEntityException, OptimisticLockException, InsufficientPermissionException, InsufficientStockException, ImmutableEntityException, ReferentialIntegrityException
    - Create AuthenticationException and AuthorizationException
    - _Requirements: 47.1, 47.2_

  - [ ] 7.2 Create GlobalExceptionHandler with @ControllerAdvice
    - Map exceptions to HTTP status codes (400, 401, 403, 404, 409, 500)
    - Return structured error responses with timestamp, status, error, code, message, path
    - Mask sensitive data in error messages
    - Log errors with correlation ID
    - _Requirements: 47.1, 47.2, 47.3, 47.4, 47.5, 47.6, 47.7, 47.8, 47.9, 47.10_

  - [ ]* 7.3 Write unit tests for exception handler
    - Test each exception type maps to correct HTTP status
    - Test error response structure
    - Test sensitive data masking

- [ ] 8. Create authentication REST API endpoints
  - [ ] 8.1 Create AuthenticationController
    - POST /api/auth/login - authenticate and return tokens
    - POST /api/auth/refresh - refresh access token
    - POST /api/auth/logout - revoke refresh token
    - Add input validation with Bean Validation
    - _Requirements: 2.1, 2.2, 2.3, 2.6, 44.1, 44.2_

  - [ ]* 8.2 Write integration tests for authentication endpoints
    - Test successful login returns both tokens
    - Test invalid credentials return 401
    - Test token refresh with valid refresh token
    - Test logout revokes refresh token

- [ ] 9. Configure Spring Security
  - [ ] 9.1 Create SecurityConfiguration
    - Configure public endpoints: /api/auth/login, /api/auth/refresh, /api/health
    - Configure protected endpoints: all other /api/** require authentication
    - Add JwtAuthenticationFilter to filter chain
    - Add CompanyContextFilter after authentication
    - Configure CORS with allowed origins from application.yml
    - Disable CSRF for stateless API
    - _Requirements: 2.7, 50.1, 50.2_

  - [ ] 9.2 Configure rate limiting with Bucket4j
    - Add rate limiting to authentication endpoints (5 req/min per IP)
    - Add rate limiting to certification endpoints (20 req/min per user)
    - Configure default rate limit (100 req/min per user)
    - Return 429 when rate limit exceeded
    - _Requirements: 2.8, 45.1, 45.2, 45.5, 45.6_

- [ ] 10. Checkpoint - Foundation complete
  - Ensure all tests pass, verify authentication flow works end-to-end, ask the user if questions arise.

## Sprint 2: Master Data (CRM, Catalog, Suppliers) (2 weeks)

- [ ] 11. Create database schema migrations for CRM module
  - [ ] 11.1 Create V002__create_crm_tables.sql migration
    - Create customers table with id, company_id, code, name, tax_identifier, address, email, phone, payment_terms, price_table_id, active, version, audit fields
    - Create price_tables table with id, company_id, code, name, valid_from, valid_to, active, version, audit fields
    - Create sales_representatives table with id, company_id, code, name, commission_rate, commission_type, only_paid, active, version, audit fields
    - Add unique constraints on (company_id, code) for each table
    - Add indexes on company_id, tax_identifier
    - _Requirements: 4.1, 4.2, 5.1, 6.1_

- [ ] 12. Implement CRM module entities and repositories
  - [ ] 12.1 Create Customer entity
    - Add fields: id, companyId, code, name, taxIdentifier, address, email, phone, paymentTerms, priceTableId, active, version, audit fields
    - Add optimistic locking with @Version
    - Add validation annotations: @NotNull, @Size, @Email
    - Add company filtering via entity listener
    - _Requirements: 4.1, 4.2, 41.1, 42.1, 44.1_

  - [ ] 12.2 Create PriceTable and SalesRepresentative entities
    - Create PriceTable with id, companyId, code, name, validFrom, validTo, active, version, audit fields
    - Create SalesRepresentative with id, companyId, code, name, commissionRate, commissionType, onlyPaid, active, version, audit fields
    - Add validation and company filtering
    - _Requirements: 5.1, 6.1_

  - [ ] 12.3 Create repositories for Customer, PriceTable, SalesRepresentative
    - Extend JpaRepository for each entity
    - Add custom query methods: findByCompanyIdAndCode, findByCompanyIdAndTaxIdentifier, searchByName
    - Add pagination support
    - _Requirements: 4.5, 5.5, 6.5_

  - [ ]* 12.4 Write property tests for customer uniqueness and validation
    - **Property 9: Customer Code Uniqueness**
    - **Validates: Requirements 4.2**
    - **Property 10: Tax Identifier Format Validation**
    - **Validates: Requirements 4.3, 16.3**

- [ ] 13. Implement CRM services
  - [ ] 13.1 Create CustomerService
    - Implement CRUD operations: create, update, findById, search, activate, deactivate
    - Validate customer code uniqueness within company
    - Validate tax identifier format
    - Normalize tax identifier before storage (uppercase, no spaces)
    - Check for references before deletion
    - _Requirements: 4.1, 4.2, 4.3, 4.5, 4.6, 4.7, 44.6_

  - [ ]* 13.2 Write property test for referenced customer deletion prevention
    - **Property 11: Referenced Customer Deletion Prevention**
    - **Validates: Requirements 4.7**

  - [ ] 13.3 Create PriceTableService
    - Implement CRUD operations for price tables
    - Validate validity periods
    - Assign price tables to customers
    - _Requirements: 5.1, 5.2, 5.4, 5.5_

  - [ ]* 13.4 Write property tests for price table application and expiration
    - **Property 12: Price Table Application**
    - **Validates: Requirements 5.3**
    - **Property 13: Expired Price Table Rejection**
    - **Validates: Requirements 5.4**

  - [ ] 13.5 Create SalesRepService
    - Implement CRUD operations for sales representatives
    - Validate commission rules
    - _Requirements: 6.1, 6.2, 6.3_

- [ ] 14. Create CRM REST API endpoints
  - [ ] 14.1 Create CustomerController
    - GET /api/customers - list customers with pagination and search
    - POST /api/customers - create customer
    - GET /api/customers/{id} - get customer by id
    - PUT /api/customers/{id} - update customer
    - DELETE /api/customers/{id} - delete customer (if not referenced)
    - Add input validation with Bean Validation
    - Return 201 with Location header on creation
    - _Requirements: 4.1, 4.5, 4.6, 4.7, 44.1, 44.2, 50.1, 50.2, 50.3, 50.6_

  - [ ] 14.2 Create PriceTableController
    - GET /api/price-tables - list price tables
    - POST /api/price-tables - create price table
    - PUT /api/price-tables/{id} - update price table
    - _Requirements: 5.1, 5.5_

  - [ ] 14.3 Create SalesRepController
    - GET /api/sales-reps - list sales representatives
    - POST /api/sales-reps - create sales representative
    - PUT /api/sales-reps/{id} - update sales representative
    - _Requirements: 6.1_

  - [ ]* 14.4 Write integration tests for CRM endpoints
    - Test customer CRUD operations
    - Test validation errors return 400
    - Test pagination and search
    - Test company isolation

- [ ] 15. Create database schema migrations for Catalog module
  - [ ] 15.1 Create V003__create_catalog_tables.sql migration
    - Create items table with id, company_id, sku, name, type, base_unit, minimum_stock, maximum_stock, allow_negative_stock, active, version, audit fields
    - Create stock_balances table with id, company_id, item_id, warehouse_id, quantity_on_hand, quantity_reserved, quantity_pre_reserved, version, updated_at, updated_by
    - Add unique constraints on (company_id, sku) for items and (company_id, item_id, warehouse_id) for stock_balances
    - Add indexes on company_id, item_id, warehouse_id, type
    - _Requirements: 7.1, 7.2, 7.3, 8.1, 8.2_

- [ ] 16. Implement Catalog module entities and repositories
  - [ ] 16.1 Create Item entity
    - Add fields: id, companyId, sku, name, type (PRODUCT/SERVICE), baseUnit, minimumStock, maximumStock, allowNegativeStock, active, version, audit fields
    - Add validation annotations
    - Add company filtering
    - _Requirements: 7.1, 7.2, 7.3, 41.1, 42.1_

  - [ ] 16.2 Create StockBalance entity
    - Add fields: id, companyId, itemId, warehouseId, quantityOnHand, quantityReserved, quantityPreReserved, version, updatedAt, updatedBy
    - Add optimistic locking with @Version
    - Add method getAvailableQuantity() = quantityOnHand - quantityReserved
    - _Requirements: 8.1, 8.2, 8.3, 8.5, 42.1_

  - [ ]* 16.3 Write property tests for item and stock balance invariants
    - **Property 14: Item SKU Uniqueness**
    - **Validates: Requirements 7.3**
    - **Property 16: Stock Balance Uniqueness Per Item-Warehouse**
    - **Validates: Requirements 8.2**
    - **Property 17: Available Quantity Calculation Invariant**
    - **Validates: Requirements 8.3**

  - [ ] 16.4 Create repositories for Item and StockBalance
    - Extend JpaRepository for each entity
    - Add custom query methods: findByCompanyIdAndSku, findByCompanyIdAndItemIdAndWarehouseId
    - Add pessimistic locking for stock balance updates
    - _Requirements: 7.5, 8.2, 8.5_

- [ ] 17. Implement Catalog services (basic operations)
  - [ ] 17.1 Create ItemService
    - Implement CRUD operations: create, update, findById, search, activate, deactivate
    - Validate SKU uniqueness within company
    - Check for references before deletion
    - _Requirements: 7.1, 7.2, 7.3, 7.5, 7.6_

  - [ ]* 17.2 Write property test for referenced item deletion prevention
    - **Property 15: Referenced Item Deletion Prevention**
    - **Validates: Requirements 7.6**

  - [ ] 17.3 Create StockService (query operations only)
    - Implement queryStockBalance by item and warehouse
    - Implement queryStockBalances with filtering
    - Calculate available quantity
    - _Requirements: 8.1, 8.2, 8.3_

- [ ] 18. Create Catalog REST API endpoints (basic operations)
  - [ ] 18.1 Create ItemController
    - GET /api/items - list items with pagination and search
    - POST /api/items - create item
    - GET /api/items/{id} - get item by id
    - PUT /api/items/{id} - update item
    - Add input validation
    - _Requirements: 7.1, 7.5, 44.1, 44.2_

  - [ ] 18.2 Create StockController (query endpoints only)
    - GET /api/stock/balances - query stock balances by item/warehouse
    - _Requirements: 8.1_

  - [ ]* 18.3 Write integration tests for Catalog endpoints
    - Test item CRUD operations
    - Test SKU uniqueness validation
    - Test stock balance queries

- [ ] 19. Create database schema migrations for Purchasing module
  - [ ] 19.1 Create V005__create_purchasing_tables.sql migration
    - Create suppliers table with id, company_id, code, name, tax_identifier, payment_terms, active, version, audit fields
    - Add unique constraint on (company_id, code)
    - Add indexes on company_id, tax_identifier
    - _Requirements: 16.1, 16.2_

- [ ] 20. Implement Purchasing module entities and repositories (suppliers only)
  - [ ] 20.1 Create Supplier entity
    - Add fields: id, companyId, code, name, taxIdentifier, paymentTerms, active, version, audit fields
    - Add validation annotations
    - Add company filtering
    - _Requirements: 16.1, 16.2, 16.3, 41.1, 42.1_

  - [ ] 20.2 Create SupplierRepository
    - Extend JpaRepository
    - Add custom query methods: findByCompanyIdAndCode, findByCompanyIdAndTaxIdentifier, searchByName
    - _Requirements: 16.5_

  - [ ]* 20.3 Write property test for supplier code uniqueness
    - **Property 38: Supplier Code Uniqueness**
    - **Validates: Requirements 16.2**

- [ ] 21. Implement Supplier service
  - [ ] 21.1 Create SupplierService
    - Implement CRUD operations: create, update, findById, search, activate, deactivate
    - Validate supplier code uniqueness within company
    - Validate tax identifier format
    - Normalize tax identifier before storage
    - Check for references before deletion
    - _Requirements: 16.1, 16.2, 16.3, 16.5, 16.6, 16.7, 44.6_

- [ ] 22. Create Supplier REST API endpoints
  - [ ] 22.1 Create SupplierController
    - GET /api/suppliers - list suppliers with pagination and search
    - POST /api/suppliers - create supplier
    - GET /api/suppliers/{id} - get supplier by id
    - PUT /api/suppliers/{id} - update supplier
    - DELETE /api/suppliers/{id} - delete supplier (if not referenced)
    - Add input validation
    - _Requirements: 16.1, 16.5, 16.6, 44.1, 44.2_

  - [ ]* 22.2 Write integration tests for Supplier endpoints
    - Test supplier CRUD operations
    - Test validation errors
    - Test company isolation

- [ ] 23. Checkpoint - Master data complete
  - Ensure all tests pass, verify CRUD operations work for customers, items, suppliers, ask the user if questions arise.

## Sprint 3: Stock Management (2 weeks)

- [ ] 24. Extend Catalog database schema for stock movements and reservations
  - [ ] 24.1 Create migration for stock movements and reservations
    - Create stock_movements table with id, company_id, item_id, warehouse_id, movement_type, quantity, unit_cost, reference_doc_type, reference_doc_id, movement_date, created_at, created_by
    - Create stock_reservations table with id, company_id, item_id, warehouse_id, quantity, status, reference_doc_type, reference_doc_id, version, created_at, created_by, updated_at, updated_by
    - Add indexes on item_id, movement_date, reference_doc_type/id, status
    - _Requirements: 9.1, 9.2, 9.3, 10.1, 10.2_

- [ ] 25. Implement stock movement entities and repositories
  - [ ] 25.1 Create StockMovement entity
    - Add fields: id, companyId, itemId, warehouseId, movementType (RECEIPT/ISSUE/ADJUSTMENT/TRANSFER/INVENTORY_ADJUSTMENT), quantity, unitCost, referenceDocType, referenceDocId, movementDate, createdAt, createdBy
    - Make entity immutable (no setters after creation)
    - Add company filtering
    - _Requirements: 9.1, 9.2, 9.3, 9.4, 9.5_

  - [ ] 25.2 Create StockReservation entity
    - Add fields: id, companyId, itemId, warehouseId, quantity, status (ACTIVE/RELEASED/CONSUMED), referenceDocType, referenceDocId, version, createdAt, createdBy, updatedAt, updatedBy
    - Add optimistic locking with @Version
    - Add company filtering
    - _Requirements: 10.1, 10.2, 10.3_

  - [ ] 25.3 Create repositories for StockMovement and StockReservation
    - Extend JpaRepository for each entity
    - Add custom query methods: findByCompanyIdAndItemId, findByReferenceDocument, findActiveReservations
    - _Requirements: 9.1, 10.1_

- [ ] 26. Implement stock movement posting with transactional integrity
  - [ ] 26.1 Extend StockService with movement posting
    - Implement postStockMovement method with @Transactional
    - Create stock movement record
    - Update stock balance atomically in same transaction
    - Use pessimistic locking on stock balance
    - Validate negative stock based on item.allowNegativeStock flag
    - Throw InsufficientStockException if negative stock not allowed and would go negative
    - _Requirements: 8.4, 8.5, 8.6, 8.7, 9.1, 9.5, 9.6, 43.5_

  - [ ]* 26.2 Write property tests for stock movement atomicity and validation
    - **Property 18: Stock Movement and Balance Atomicity**
    - **Validates: Requirements 8.4**
    - **Property 19: Negative Stock Allowance**
    - **Validates: Requirements 8.6**
    - **Property 20: Negative Stock Prevention**
    - **Validates: Requirements 8.7**
    - **Property 21: Stock Movement Immutability**
    - **Validates: Requirements 9.5**

  - [ ]* 26.3 Write integration test for concurrent stock updates
    - Test two threads updating same stock balance simultaneously
    - Verify optimistic locking prevents data corruption
    - _Requirements: 8.5, 42.1, 42.3_

- [ ] 27. Implement stock reservation management
  - [ ] 27.1 Extend StockService with reservation operations
    - Implement createReservation method with @Transactional
    - Validate available quantity (on_hand - reserved) >= requested quantity
    - Create reservation record with ACTIVE status
    - Update stock balance quantity_reserved atomically
    - Use pessimistic locking on stock balance
    - _Requirements: 10.1, 10.2, 10.3, 10.6_

  - [ ] 27.2 Implement releaseReservation method
    - Update reservation status to RELEASED
    - Decrease stock balance quantity_reserved atomically
    - Use pessimistic locking on stock balance
    - _Requirements: 10.2, 10.4_

  - [ ] 27.3 Implement consumeReservation method
    - Update reservation status to CONSUMED
    - Decrease both quantity_reserved and quantity_on_hand atomically
    - Use pessimistic locking on stock balance
    - _Requirements: 10.2, 10.5_

  - [ ]* 27.4 Write property tests for stock reservation operations
    - **Property 22: Stock Reservation Increases Reserved Quantity**
    - **Validates: Requirements 10.3**
    - **Property 23: Stock Reservation Release Decreases Reserved Quantity**
    - **Validates: Requirements 10.4**
    - **Property 24: Stock Reservation Consumption Updates Both Quantities**
    - **Validates: Requirements 10.5**
    - **Property 25: Stock Reservation Availability Check**
    - **Validates: Requirements 10.6**

- [ ] 28. Implement physical inventory count
  - [ ] 28.1 Create InventoryCount entity and repository
    - Add fields: id, companyId, warehouseId, countDate, status (DRAFT/IN_PROGRESS/POSTED), version, audit fields
    - Create InventoryCountLine entity with id, countId, itemId, systemQuantity, countedQuantity, adjustmentQuantity
    - _Requirements: 11.1, 11.2_

  - [ ] 28.2 Create InventoryService
    - Implement createInventoryCount method
    - Implement recordCountedQuantity method
    - Calculate adjustment quantities (counted - system)
    - Implement postInventoryCount method with @Transactional
    - Create stock adjustment movements for all discrepancies
    - Update stock balances atomically
    - Update count status to POSTED
    - Prevent modification of posted counts
    - _Requirements: 11.1, 11.2, 11.3, 11.4, 11.5, 11.6, 11.7_

  - [ ]* 28.3 Write integration test for inventory count posting
    - Test count posting creates movements and updates balances atomically
    - Test posted count cannot be modified

- [ ] 29. Create Stock REST API endpoints for movements and reservations
  - [ ] 29.1 Extend StockController with movement endpoints
    - POST /api/stock/movements - post stock movement
    - GET /api/stock/movements - list stock movements with filtering
    - Add input validation
    - Require STOCK_ADJUST permission for manual adjustments
    - _Requirements: 9.1, 9.2, 44.1_

  - [ ] 29.2 Add reservation endpoints to StockController
    - POST /api/stock/reservations - create stock reservation
    - PUT /api/stock/reservations/{id}/release - release reservation
    - PUT /api/stock/reservations/{id}/consume - consume reservation
    - _Requirements: 10.1, 10.2_

  - [ ] 29.3 Create InventoryController
    - POST /api/inventory/counts - create inventory count
    - PUT /api/inventory/counts/{id}/lines - record counted quantities
    - POST /api/inventory/counts/{id}/post - post inventory count
    - _Requirements: 11.1, 11.2, 11.5_

  - [ ]* 29.4 Write integration tests for stock endpoints
    - Test movement posting with balance updates
    - Test reservation lifecycle (create, release, consume)
    - Test inventory count posting

- [ ] 30. Checkpoint - Stock management complete
  - Ensure all tests pass, verify stock movements update balances correctly, verify reservations work, ask the user if questions arise.

## Sprint 4: Sales Core (3 weeks)

- [ ] 31. Create database schema migrations for Sales module
  - [ ] 31.1 Create V004__create_sales_tables.sql migration
    - Create sales_document_types table with id, company_id, code, name, has_stock_effect, has_ar_effect, has_treasury_effect, version, created_at, created_by
    - Create sales_documents table with id, company_id, document_type_id, document_number, customer_id, sales_rep_id, document_date, currency, status, subtotal, tax_total, total_amount, certification_hash, certified_at, certified_by, version, audit fields
    - Create sales_document_lines table with id, sales_document_id, line_number, item_id, description, quantity, unit_price, discount_percent, vat_rate, line_total, created_at
    - Add unique constraints on (company_id, document_type_id, document_number)
    - Add indexes on customer_id, document_date, status
    - _Requirements: 12.1, 12.2, 12.3, 12.4, 12.5_

- [ ] 32. Implement Sales module entities and repositories
  - [ ] 32.1 Create SalesDocumentType entity
    - Add fields: id, companyId, code, name, hasStockEffect, hasArEffect, hasTreasuryEffect, version, createdAt, createdBy
    - Add company filtering
    - _Requirements: 12.1_

  - [ ] 32.2 Create SalesDocument entity
    - Add fields: id, companyId, documentTypeId, documentNumber, customerId, salesRepId, documentDate, currency, status (DRAFT/ISSUED/CERTIFIED/CANCELLED), subtotal, taxTotal, totalAmount, certificationHash, certifiedAt, certifiedBy, version, audit fields
    - Add optimistic locking with @Version
    - Add one-to-many relationship with SalesDocumentLine
    - Add company filtering
    - _Requirements: 12.2, 12.3, 12.4, 12.5, 41.1, 42.1_

  - [ ] 32.3 Create SalesDocumentLine entity
    - Add fields: id, salesDocumentId, lineNumber, itemId, description, quantity, unitPrice, discountPercent, vatRate, lineTotal, createdAt
    - Add cascade delete from parent document
    - _Requirements: 12.5_

  - [ ] 32.4 Create repositories for SalesDocumentType, SalesDocument, SalesDocumentLine
    - Extend JpaRepository for each entity
    - Add custom query methods: findByCompanyIdAndStatus, findByCustomerId, getNextDocumentNumber
    - _Requirements: 12.3, 12.4_

- [ ] 33. Implement sales document CRUD operations (draft status)
  - [ ] 33.1 Create SalesDocumentService
    - Implement createSalesDocument method
    - Validate customer is active
    - Initialize status to DRAFT
    - Generate sequential document number per type and company
    - Calculate line totals, subtotal, tax total, total amount
    - Apply price table if customer has one assigned
    - _Requirements: 12.3, 12.4, 12.5, 12.6, 12.7, 5.3_

  - [ ]* 33.2 Write property tests for sales document creation
    - **Property 26: Sales Document Number Sequentiality**
    - **Validates: Requirements 12.3**
    - **Property 27: Inactive Customer Rejection**
    - **Validates: Requirements 12.6**
    - **Property 28: New Sales Document Draft Status**
    - **Validates: Requirements 12.7**

  - [ ] 33.3 Implement updateSalesDocument method
    - Validate document is in DRAFT status
    - Allow modification of all fields
    - Recalculate totals
    - Throw ImmutableEntityException if document is CERTIFIED
    - _Requirements: 12.8, 12.9_

  - [ ]* 33.4 Write property tests for document modification rules
    - **Property 29: Draft Document Modification Allowed**
    - **Validates: Requirements 12.8**
    - **Property 30: Certified Document Modification Prevention**
    - **Validates: Requirements 12.9**

  - [ ] 33.5 Implement findById, search, and query methods
    - Support filtering by customer, date range, status
    - Support pagination
    - _Requirements: 12.4_

- [ ] 34. Implement event-driven architecture for sales certification
  - [ ] 34.1 Create application event classes
    - Create SalesDocumentCertifiedEvent with documentId, companyId, customerId, lines, totals, documentType
    - Create PurchaseInvoicePostedEvent (for later use)
    - Create ReceiptIssuedEvent (for later use)
    - Create SupplierPaymentIssuedEvent (for later use)
    - _Requirements: 49.1, 49.2_

  - [ ] 34.2 Create event handler infrastructure
    - Create @EventListener methods in each module to handle events
    - Ensure handlers execute within publisher's transaction (@TransactionalEventListener with MANDATORY phase)
    - _Requirements: 49.6_

- [ ] 35. Implement sales document certification with transactional integrity
  - [ ] 35.1 Create CertificationService
    - Implement certifySalesDocument method with @Transactional
    - Validate document is in DRAFT status
    - Validate customer is active
    - Validate all lines have valid items and quantities
    - Update document status to CERTIFIED
    - Set certifiedAt timestamp and certifiedBy user
    - Calculate and store certification hash (SHA-256 of document content)
    - Publish SalesDocumentCertifiedEvent
    - Require SALES_DOC_CERTIFY permission
    - _Requirements: 13.1, 13.2, 13.6, 13.7, 13.8, 43.1_

  - [ ]* 35.2 Write property tests for certification validation
    - **Property 31: Sales Certification Status Update**
    - **Validates: Requirements 13.1**
    - **Property 35: Sales Certification Hash Generation**
    - **Validates: Requirements 13.6**
    - **Property 36: Invalid Sales Document Certification Prevention**
    - **Validates: Requirements 13.7**
    - **Property 37: Sales Certification Permission Requirement**
    - **Validates: Requirements 13.8**

  - [ ] 35.3 Create StockEventHandler in Catalog module
    - Listen for SalesDocumentCertifiedEvent
    - If document type has stock effects, create stock ISSUE movements for all product lines
    - Update stock balances atomically in same transaction
    - _Requirements: 13.3, 49.2, 49.6_

  - [ ]* 35.4 Write property test for sales certification stock effects
    - **Property 32: Sales Certification Stock Effects**
    - **Validates: Requirements 13.3**

  - [ ]* 35.5 Write integration test for certification transactional integrity
    - Test certification with stock effects creates movements and updates balances
    - Test rollback if any operation fails
    - Test certification hash is stored correctly
    - _Requirements: 13.1, 13.3, 13.6, 43.1_

- [ ] 36. Implement sales document cancellation
  - [ ] 36.1 Extend SalesDocumentService with cancellation
    - Implement cancelSalesDocument method
    - Validate document is in DRAFT status
    - Update status to CANCELLED
    - Release any active stock reservations
    - Require SALES_DOC_CANCEL permission
    - _Requirements: 14.1, 14.2, 14.4, 14.5_

  - [ ]* 36.2 Write unit tests for cancellation
    - Test draft documents can be cancelled
    - Test certified documents cannot be cancelled
    - Test reservations are released on cancellation

- [ ] 37. Create Sales REST API endpoints
  - [ ] 37.1 Create SalesDocumentController
    - GET /api/sales/documents - list sales documents with pagination and filtering
    - POST /api/sales/documents - create sales document (draft)
    - GET /api/sales/documents/{id} - get sales document details
    - PUT /api/sales/documents/{id} - update sales document (draft only)
    - POST /api/sales/documents/{id}/certify - certify sales document
    - POST /api/sales/documents/{id}/cancel - cancel sales document
    - Add input validation
    - Return 201 with Location header on creation
    - _Requirements: 12.1, 12.4, 12.8, 13.8, 14.5, 44.1, 50.6_

  - [ ]* 37.2 Write integration tests for sales endpoints
    - Test document creation in draft status
    - Test document update only works for draft
    - Test certification requires permission
    - Test certification updates status and creates stock movements
    - Test cancellation releases reservations

- [ ] 38. Checkpoint - Sales core complete
  - Ensure all tests pass, verify certification creates stock movements atomically, verify permissions work, ask the user if questions arise.

## Sprint 5: Financial Core (ARAP, Treasury) (3 weeks)

- [ ] 39. Create database schema migrations for ARAP module
  - [ ] 39.1 Create V006__create_arap_tables.sql migration
    - Create ledger_entries table with id, company_id, party_type, party_id, document_type, document_id, entry_date, due_date, debit_amount, credit_amount, status, settlement_id, version, audit fields
    - Create settlements table with id, company_id, settlement_date, settlement_type, total_amount, created_at, created_by
    - Create settlement_items table with id, settlement_id, ledger_entry_id, settled_amount
    - Add indexes on party_type/party_id, status, due_date, document_type/document_id
    - _Requirements: 21.1, 21.2, 22.1, 23.1_

- [ ] 40. Implement ARAP module entities and repositories
  - [ ] 40.1 Create LedgerEntry entity
    - Add fields: id, companyId, partyType (CUSTOMER/SUPPLIER), partyId, documentType, documentId, entryDate, dueDate, debitAmount, creditAmount, status (OPEN/SETTLED/WRITEOFF), settlementId, version, audit fields
    - Add optimistic locking with @Version
    - Add company filtering
    - _Requirements: 21.1, 21.2, 22.1, 41.1, 42.1_

  - [ ] 40.2 Create Settlement and SettlementItem entities
    - Create Settlement with id, companyId, settlementDate, settlementType (RECEIPT/PAYMENT/NETTING), totalAmount, createdAt, createdBy
    - Create SettlementItem with id, settlementId, ledgerEntryId, settledAmount
    - _Requirements: 23.1, 24.1_

  - [ ] 40.3 Create repositories for LedgerEntry, Settlement, SettlementItem
    - Extend JpaRepository for each entity
    - Add custom query methods: findOpenItemsByParty, findByPartyAndStatus, calculateBalance
    - _Requirements: 21.7, 22.5_

- [ ] 41. Implement ledger service and balance calculations
  - [ ] 41.1 Create LedgerService
    - Implement queryLedgerEntries by party, status, due date
    - Implement calculateCustomerBalance (sum debit - sum credit)
    - Implement calculateSupplierBalance (sum credit - sum debit)
    - Implement findOpenItems by party
    - _Requirements: 21.1, 21.3, 21.7, 22.2, 22.5_

  - [ ]* 41.2 Write property tests for balance calculations
    - **Property 43: Customer Balance Calculation Invariant**
    - **Validates: Requirements 21.3**
    - **Property 45: Supplier Balance Calculation Invariant**
    - **Validates: Requirements 22.2**

- [ ] 42. Integrate ARAP with sales certification
  - [ ] 42.1 Create ARAPEventHandler in ARAP module
    - Listen for SalesDocumentCertifiedEvent
    - If document type has AR effects, create debit ledger entry for customer
    - Set entry_date to document_date, due_date based on payment terms
    - Set debit_amount to total_amount, credit_amount to 0
    - Set status to OPEN
    - Execute in same transaction as certification
    - _Requirements: 13.4, 21.4, 49.2, 49.6_

  - [ ]* 42.2 Write property test for sales certification AR effects
    - **Property 33: Sales Certification AR Effects**
    - **Validates: Requirements 13.4**

  - [ ]* 42.3 Write integration test for sales certification with AR effects
    - Test certification creates ledger entry atomically
    - Test rollback if ledger entry creation fails

- [ ] 43. Create database schema migrations for Treasury module
  - [ ] 43.1 Create V007__create_treasury_tables.sql migration
    - Create treasury_accounts table with id, company_id, account_code, name, account_type, balance, iban, version, audit fields
    - Create treasury_movements table with id, company_id, account_id, movement_date, movement_type, amount, reference_type, reference_id, description, created_at, created_by
    - Create forecast_movements table with id, company_id, expected_date, amount, direction, source_type, source_id, status, realized_at, version, created_at, updated_at
    - Add indexes on account_id, movement_date, reference_type/reference_id, expected_date, status, source_type/source_id
    - _Requirements: 27.1, 27.2, 28.1, 28.2_

- [ ] 44. Implement Treasury module entities and repositories
  - [ ] 44.1 Create TreasuryAccount entity
    - Add fields: id, companyId, accountCode, name, accountType (CASH/BANK), balance, iban, version, audit fields
    - Add optimistic locking with @Version
    - Add company filtering
    - _Requirements: 27.1, 41.1, 42.1_

  - [ ] 44.2 Create TreasuryMovement entity
    - Add fields: id, companyId, accountId, movementDate, movementType (RECEIPT/PAYMENT/TRANSFER/BANK_CHARGE/INTEREST), amount, referenceType, referenceId, description, createdAt, createdBy
    - Make entity immutable (no setters after creation)
    - Add company filtering
    - _Requirements: 27.2, 27.7_

  - [ ] 44.3 Create ForecastMovement entity
    - Add fields: id, companyId, expectedDate, amount, direction (RECEIPT/PAYMENT), sourceType, sourceId, status (PLANNED/REALIZED/OVERDUE), realizedAt, version, createdAt, updatedAt
    - Add optimistic locking with @Version
    - Add company filtering
    - _Requirements: 28.1, 28.2_

  - [ ] 44.4 Create repositories for TreasuryAccount, TreasuryMovement, ForecastMovement
    - Extend JpaRepository for each entity
    - Add custom query methods: findByCompanyIdAndAccountCode, findMovementsByAccount, findPlannedForecastsByDateRange
    - _Requirements: 27.1, 27.2, 28.1_

- [ ] 45. Implement treasury movement service
  - [ ] 45.1 Create TreasuryMovementService
    - Implement createTreasuryMovement method with @Transactional
    - Create movement record
    - Update account balance atomically in same transaction
    - Use pessimistic locking on account balance
    - Prevent modification/deletion of posted movements
    - _Requirements: 27.2, 27.4, 27.5, 27.7, 43.5_

  - [ ]* 45.2 Write property tests for treasury movement operations
    - **Property 51: Treasury Movement Balance Update Atomicity**
    - **Validates: Requirements 27.4**
    - **Property 52: Treasury Movement Immutability**
    - **Validates: Requirements 27.7**
    - **Property 53: Treasury Account Balance Calculation Invariant**
    - **Validates: Requirements 27.8**

- [ ] 46. Implement forecast treasury service
  - [ ] 46.1 Create ForecastService
    - Implement createForecastMovement method
    - Implement realizeForecastMovement method to mark as REALIZED
    - Implement queryForecastsByDateRange
    - Implement calculateForecastBalance (real balance + planned movements)
    - _Requirements: 28.1, 28.2, 28.7, 28.8_

  - [ ]* 46.2 Write property test for forecast balance calculation
    - **Property 54: Treasury Forecast Balance Calculation Invariant**
    - **Validates: Requirements 28.7**

- [ ] 47. Integrate Treasury with sales certification
  - [ ] 47.1 Create TreasuryEventHandler in Treasury module
    - Listen for SalesDocumentCertifiedEvent
    - If document type has treasury effects and payment terms are credit, create forecast receipt movement
    - Set expected_date based on payment terms due date
    - Set amount to total_amount, direction to RECEIPT
    - Set source_type to SALES_DOCUMENT, source_id to document_id
    - Set status to PLANNED
    - Execute in same transaction as certification
    - _Requirements: 13.5, 28.3, 49.2, 49.6_

  - [ ]* 47.2 Write property test for sales certification treasury effects
    - **Property 34: Sales Certification Treasury Forecast Effects**
    - **Validates: Requirements 13.5**

  - [ ]* 47.3 Write integration test for complete sales certification flow
    - Test certification creates stock movements, AR ledger entries, and treasury forecast atomically
    - Test all operations commit or rollback together
    - _Requirements: 13.1, 13.3, 13.4, 13.5, 43.1_

- [ ] 48. Implement customer receipt processing with settlement
  - [ ] 48.1 Create ReceiptService in ARAP module
    - Implement processCustomerReceipt method with @Transactional
    - Create credit ledger entry for customer
    - Settle specified open debit ledger entries
    - Update ledger entry statuses to SETTLED
    - Create settlement record with settlement items
    - Validate settlement amounts match open item amounts
    - Publish ReceiptIssuedEvent
    - Require AR_RECEIPT_ISSUE permission
    - _Requirements: 23.1, 23.2, 23.3, 23.6, 23.8, 43.2, 49.4_

  - [ ]* 48.2 Write property tests for receipt processing
    - **Property 44: Customer Receipt Credit Entry Creation**
    - **Validates: Requirements 21.5**
    - **Property 46: Customer Receipt Settlement Atomicity**
    - **Validates: Requirements 23.2**
    - **Property 49: Settlement Amount Validation**
    - **Validates: Requirements 23.6**
    - **Property 50: Receipt Permission Requirement**
    - **Validates: Requirements 23.8**

  - [ ] 48.3 Extend TreasuryEventHandler to handle receipts
    - Listen for ReceiptIssuedEvent
    - Create real treasury movement (RECEIPT type)
    - Update treasury account balance
    - Mark related forecast movements as REALIZED
    - Execute in same transaction as receipt processing
    - _Requirements: 23.4, 23.5, 28.5, 49.4, 49.6_

  - [ ]* 48.4 Write property tests for receipt treasury effects
    - **Property 47: Customer Receipt Treasury Effects**
    - **Validates: Requirements 23.4**
    - **Property 48: Customer Receipt Forecast Realization**
    - **Validates: Requirements 23.5**

  - [ ]* 48.5 Write integration test for complete receipt processing flow
    - Test receipt creates credit entry, settles open items, creates treasury movement, realizes forecast atomically
    - Test rollback if any operation fails
    - _Requirements: 23.1, 23.2, 23.4, 23.5, 43.2_

- [ ] 49. Implement supplier payment processing with settlement
  - [ ] 49.1 Create PaymentService in ARAP module
    - Implement processSupplierPayment method with @Transactional
    - Create debit ledger entry for supplier
    - Settle specified open credit ledger entries
    - Update ledger entry statuses to SETTLED
    - Create settlement record with settlement items
    - Validate settlement amounts match open item amounts
    - Publish SupplierPaymentIssuedEvent
    - Require AP_PAYMENT_ISSUE permission
    - _Requirements: 24.1, 24.2, 24.3, 24.6, 24.8, 43.3, 49.5_

  - [ ] 49.2 Extend TreasuryEventHandler to handle payments
    - Listen for SupplierPaymentIssuedEvent
    - Create real treasury movement (PAYMENT type)
    - Update treasury account balance
    - Mark related forecast movements as REALIZED
    - Execute in same transaction as payment processing
    - _Requirements: 24.4, 24.5, 28.6, 49.5, 49.6_

  - [ ]* 49.3 Write integration test for complete payment processing flow
    - Test payment creates debit entry, settles open items, creates treasury movement, realizes forecast atomically
    - Test rollback if any operation fails
    - _Requirements: 24.1, 24.2, 24.4, 24.5, 43.3_

- [ ] 50. Implement bad debt management
  - [ ] 50.1 Extend LedgerService with bad debt operations
    - Implement markAsBadDebt method
    - Update ledger entry status to WRITEOFF
    - Record reason and timestamp
    - Require MARK_BAD_DEBT permission
    - _Requirements: 25.1, 25.2, 25.3, 25.5_

  - [ ]* 50.2 Write unit tests for bad debt marking
    - Test status update to WRITEOFF
    - Test bad debt entries excluded from aging reports

- [ ] 51. Create ARAP REST API endpoints
  - [ ] 51.1 Create LedgerController
    - GET /api/arap/ledger/customer/{id} - get customer ledger entries
    - GET /api/arap/ledger/supplier/{id} - get supplier ledger entries
    - GET /api/arap/open-items/customer/{id} - get open customer items
    - GET /api/arap/open-items/supplier/{id} - get open supplier items
    - POST /api/arap/bad-debt - mark ledger entry as bad debt
    - _Requirements: 21.7, 22.5, 25.1_

  - [ ] 51.2 Create ReceiptController
    - POST /api/arap/receipts - process customer receipt
    - Add input validation
    - Require AR_RECEIPT_ISSUE permission
    - _Requirements: 23.1, 23.8, 44.1_

  - [ ] 51.3 Create PaymentController
    - POST /api/arap/payments - process supplier payment
    - Add input validation
    - Require AP_PAYMENT_ISSUE permission
    - _Requirements: 24.1, 24.8, 44.1_

  - [ ]* 51.4 Write integration tests for ARAP endpoints
    - Test receipt processing with settlement
    - Test payment processing with settlement
    - Test permissions are enforced

- [ ] 52. Create Treasury REST API endpoints
  - [ ] 52.1 Create TreasuryController
    - GET /api/treasury/accounts - list treasury accounts
    - POST /api/treasury/accounts - create treasury account
    - GET /api/treasury/movements - list real movements with filtering
    - POST /api/treasury/movements - create real movement
    - GET /api/treasury/forecast - query forecast movements
    - GET /api/treasury/position - get treasury position (real + forecast)
    - _Requirements: 27.1, 27.2, 28.1, 28.8_

  - [ ]* 52.2 Write integration tests for Treasury endpoints
    - Test movement creation updates account balance
    - Test forecast queries
    - Test position calculation

- [ ] 53. Checkpoint - Financial core complete
  - Ensure all tests pass, verify receipt/payment processing works atomically with treasury, verify all events trigger correctly, ask the user if questions arise.

## Sprint 6: Purchasing & Reporting (2 weeks)

- [ ] 54. Extend Purchasing database schema for orders and invoices
  - [ ] 54.1 Create migration for purchase orders and invoices
    - Create purchase_orders table with id, company_id, order_number, supplier_id, order_date, status, total_amount, version, audit fields
    - Create purchase_order_lines table with id, purchase_order_id, line_number, item_id, quantity, unit_price, quantity_received
    - Create purchase_invoices table with id, company_id, supplier_id, invoice_number, invoice_date, status, subtotal, tax_total, withholding_tax, total_amount, version, audit fields
    - Create purchase_invoice_lines table with id, purchase_invoice_id, line_number, item_id, description, quantity, unit_cost, extra_cost
    - Add unique constraints and indexes
    - _Requirements: 17.1, 17.2, 17.3, 19.1, 19.2, 19.3_

- [ ] 55. Implement purchase order entities and service
  - [ ] 55.1 Create PurchaseOrder and PurchaseOrderLine entities
    - Add fields for PurchaseOrder: id, companyId, orderNumber, supplierId, orderDate, status (DRAFT/SENT/RECEIVED/CLOSED), totalAmount, version, audit fields
    - Add fields for PurchaseOrderLine: id, purchaseOrderId, lineNumber, itemId, quantity, unitPrice, quantityReceived
    - Add optimistic locking and company filtering
    - _Requirements: 17.1, 17.2, 17.3, 41.1, 42.1_

  - [ ] 55.2 Create PurchaseOrderService
    - Implement CRUD operations for purchase orders
    - Validate supplier is active
    - Allow modification of draft orders only
    - Prevent modification of received/closed orders
    - _Requirements: 17.1, 17.2, 17.4, 17.5, 17.6_

  - [ ] 55.3 Implement purchase receipt processing
    - Implement receivePurchaseOrder method with @Transactional
    - Update order status to RECEIVED
    - Create stock receipt movements for all product lines
    - Update stock balances atomically
    - Support partial receipts with quantity tracking
    - Validate received quantity does not exceed ordered quantity
    - _Requirements: 18.1, 18.2, 18.3, 18.4, 18.5_

  - [ ]* 55.4 Write property test for purchase receipt stock effects
    - **Property 39: Purchase Receipt Stock Effects**
    - **Validates: Requirements 18.2**

  - [ ]* 55.5 Write integration test for purchase receipt processing
    - Test receipt creates stock movements and updates balances atomically
    - Test partial receipt tracking

- [ ] 56. Implement purchase invoice entities and service
  - [ ] 56.1 Create PurchaseInvoice and PurchaseInvoiceLine entities
    - Add fields for PurchaseInvoice: id, companyId, supplierId, invoiceNumber, invoiceDate, status (DRAFT/POSTED/PAID), subtotal, taxTotal, withholdingTax, totalAmount, version, audit fields
    - Add fields for PurchaseInvoiceLine: id, purchaseInvoiceId, lineNumber, itemId, description, quantity, unitCost, extraCost
    - Add optimistic locking and company filtering
    - _Requirements: 19.1, 19.2, 19.3, 41.1, 42.1_

  - [ ] 56.2 Create PurchaseInvoiceService
    - Implement CRUD operations for purchase invoices
    - Calculate withholding tax
    - Prevent modification of posted invoices
    - _Requirements: 19.1, 19.2, 19.7, 19.8_

  - [ ] 56.3 Implement purchase invoice posting
    - Implement postPurchaseInvoice method with @Transactional
    - Create credit ledger entries in ARAP module
    - Create forecast payment movements in Treasury module
    - If invoice includes unreceived stock items, create stock receipt movements
    - Publish PurchaseInvoicePostedEvent
    - Require PURCHASE_POST_INVOICE permission
    - _Requirements: 19.4, 19.5, 19.6, 19.9, 43.4, 49.3_

  - [ ] 56.4 Extend ARAPEventHandler to handle purchase invoices
    - Listen for PurchaseInvoicePostedEvent
    - Create credit ledger entry for supplier
    - Execute in same transaction as posting
    - _Requirements: 19.4, 22.3, 49.3, 49.6_

  - [ ]* 56.5 Write property tests for purchase invoice posting effects
    - **Property 40: Purchase Invoice Posting AR Effects**
    - **Validates: Requirements 19.4**
    - **Property 41: Purchase Invoice Posting Treasury Forecast Effects**
    - **Validates: Requirements 19.5**
    - **Property 42: Purchase Invoice Unreceived Stock Effects**
    - **Validates: Requirements 19.6**

  - [ ] 56.6 Extend TreasuryEventHandler to handle purchase invoices
    - Listen for PurchaseInvoicePostedEvent
    - Create forecast payment movement
    - Execute in same transaction as posting
    - _Requirements: 19.5, 28.4, 49.3, 49.6_

  - [ ]* 56.7 Write integration test for purchase invoice posting flow
    - Test posting creates ledger entry, forecast movement, and optional stock movements atomically
    - Test rollback if any operation fails
    - _Requirements: 19.4, 19.5, 19.6, 43.4_

- [ ] 57. Create Purchasing REST API endpoints
  - [ ] 57.1 Create PurchaseOrderController
    - GET /api/purchase/orders - list purchase orders
    - POST /api/purchase/orders - create purchase order
    - GET /api/purchase/orders/{id} - get purchase order details
    - PUT /api/purchase/orders/{id} - update purchase order (draft only)
    - POST /api/purchase/orders/{id}/receive - receive purchase order
    - _Requirements: 17.1, 17.2, 18.1_

  - [ ] 57.2 Create PurchaseInvoiceController
    - GET /api/purchase/invoices - list purchase invoices
    - POST /api/purchase/invoices - create purchase invoice
    - GET /api/purchase/invoices/{id} - get purchase invoice details
    - POST /api/purchase/invoices/{id}/post - post purchase invoice
    - Require PURCHASE_POST_INVOICE permission for posting
    - _Requirements: 19.1, 19.2, 19.9_

  - [ ]* 57.3 Write integration tests for Purchasing endpoints
    - Test purchase order receipt creates stock movements
    - Test purchase invoice posting creates ledger entries and forecast
    - Test permissions are enforced

- [ ] 58. Implement Reporting module services
  - [ ] 58.1 Create SalesReportService
    - Implement generateSalesReport with filters for date range, customer, item
    - Calculate total sales amount, quantity sold, number of documents
    - Support grouping by customer, item, sales representative, time period
    - Filter by company identifier
    - _Requirements: 36.1, 36.2, 36.3, 36.5_

  - [ ] 58.2 Create StockReportService
    - Implement generateStockShortageReport
    - List items with quantity_on_hand < minimum_stock
    - Calculate shortage quantity (minimum - on_hand)
    - Include item details, warehouse, current quantity, minimum stock
    - Support filtering by warehouse
    - _Requirements: 37.1, 37.2, 37.3, 37.4_

  - [ ] 58.3 Create ARReportService
    - Implement generateARAgingReport
    - Group customer balances by age brackets: current, 1-30 days, 31-60 days, 61-90 days, over 90 days
    - Calculate age as current date minus due date
    - Include customer details and total balance
    - Exclude bad debt entries
    - _Requirements: 38.1, 38.2, 38.3, 38.4, 38.5_

  - [ ] 58.4 Create TreasuryReportService
    - Implement generateTreasuryPositionReport
    - Show real balance, forecast balance, budget balance (Phase 2)
    - Support queries by date range
    - Calculate forecast balance as real + planned movements
    - Include account details and movement summaries
    - _Requirements: 39.1, 39.2, 39.3, 39.4_

- [ ] 59. Implement export service for CSV/XLSX formats
  - [ ] 59.1 Create ExportService
    - Implement exportToCSV method for generic data export
    - Implement exportToXLSX method using Apache POI
    - Support column headers and data formatting
    - _Requirements: 36.4, 37.5, 38.6, 39.5_

- [ ] 60. Create Reporting REST API endpoints
  - [ ] 60.1 Create ReportController
    - GET /api/reports/sales - generate sales report with filters
    - GET /api/reports/stock/shortage - generate stock shortage report
    - GET /api/reports/ar/aging - generate AR aging report
    - GET /api/reports/treasury/position - generate treasury position report
    - Support export format parameter (CSV/XLSX)
    - Return appropriate content type for exports
    - _Requirements: 36.1, 37.1, 38.1, 39.1_

  - [ ]* 60.2 Write integration tests for Reporting endpoints
    - Test sales report generation with filters
    - Test stock shortage report
    - Test AR aging report excludes bad debts
    - Test treasury position report
    - Test CSV/XLSX export

- [ ] 61. Checkpoint - Purchasing and reporting complete
  - Ensure all tests pass, verify purchase invoice posting works atomically, verify reports generate correctly, ask the user if questions arise.

## Sprint 7: Testing & Polish (2 weeks)

- [ ] 62. Complete property-based test suite
  - [ ] 62.1 Implement remaining validation property tests
    - **Property 60: Required Field Validation**
    - **Validates: Requirements 44.2**
    - **Property 61: Field Format Validation**
    - **Validates: Requirements 44.3**
    - **Property 62: Numeric Range Validation**
    - **Validates: Requirements 44.4**
    - **Property 63: Data Normalization Before Storage**
    - **Validates: Requirements 44.6**

  - [ ] 62.2 Implement audit field property tests
    - **Property 57: Audit Field Population on Creation**
    - **Validates: Requirements 41.2**
    - **Property 58: Audit Field Immutability**
    - **Validates: Requirements 41.4**
    - **Property 59: Version Field Increment on Update**
    - **Validates: Requirements 42.5**

  - [ ]* 62.3 Review all 63 properties are implemented
    - Verify each property test references design document property number
    - Verify minimum 100 iterations per property test
    - Verify all property tests pass

- [ ] 63. Complete integration test coverage for critical flows
  - [ ]* 63.1 Write end-to-end test for complete sales flow
    - Create customer, create item, create sales document, certify document
    - Verify stock movements, ledger entries, forecast movements created
    - Process customer receipt, verify settlement and treasury movement
    - _Requirements: 12.1-13.8, 21.1-23.8, 27.1-28.8_

  - [ ]* 63.2 Write end-to-end test for complete purchasing flow
    - Create supplier, create item, create purchase order, receive order
    - Create purchase invoice, post invoice
    - Verify stock movements, ledger entries, forecast movements created
    - Process supplier payment, verify settlement and treasury movement
    - _Requirements: 16.1-19.9, 22.1-24.8, 27.1-28.8_

  - [ ]* 63.3 Write concurrent modification tests
    - Test concurrent stock balance updates with optimistic locking
    - Test concurrent ledger entry updates with optimistic locking
    - Test concurrent treasury account updates with optimistic locking
    - Verify OptimisticLockException is thrown and handled correctly
    - _Requirements: 8.5, 21.6, 27.5, 42.1, 42.3_

- [ ] 64. Performance testing and optimization
  - [ ]* 64.1 Create performance test suite
    - Test sales certification: < 500ms for document with 50 lines
    - Test receipt processing: < 300ms for settlement of 10 open items
    - Test stock balance queries: < 100ms for 1000 items
    - Test report generation: < 2s for 10,000 records

  - [ ] 64.2 Optimize database queries
    - Add missing indexes identified during performance testing
    - Optimize N+1 query problems with fetch joins
    - Add database query logging and analysis
    - _Requirements: 8.5, 21.7, 27.2_

  - [ ] 64.3 Configure connection pooling
    - Tune Hikari connection pool settings
    - Monitor connection usage and adjust pool size
    - _Requirements: 46.1_

- [ ] 65. Security hardening
  - [ ] 65.1 Review and test authentication security
    - Verify JWT tokens expire correctly
    - Verify refresh tokens are hashed before storage
    - Verify revoked tokens are rejected
    - Test rate limiting on authentication endpoints
    - _Requirements: 2.1, 2.2, 2.4, 2.5, 2.8, 45.1_

  - [ ] 65.2 Review and test authorization
    - Verify all protected endpoints require authentication
    - Verify permission checks work correctly
    - Test company isolation prevents cross-company access
    - _Requirements: 1.3, 1.4, 2.7, 3.3_

  - [ ] 65.3 Review error handling and logging
    - Verify sensitive data is masked in error messages
    - Verify sensitive data is masked in logs
    - Verify correlation IDs are logged for request tracing
    - Test all exception types return correct HTTP status codes
    - _Requirements: 47.9, 47.10_

- [ ] 66. Documentation and deployment preparation
  - [ ] 66.1 Create API documentation
    - Document all REST endpoints with request/response examples
    - Document authentication flow
    - Document error response format
    - Document pagination and filtering parameters

  - [ ] 66.2 Create deployment guide
    - Document environment variables required
    - Document database setup and migration process
    - Document configuration options in application.yml
    - Document monitoring and logging setup

  - [ ] 66.3 Create developer guide
    - Document module structure and dependencies
    - Document event-driven architecture
    - Document testing strategy (unit + property tests)
    - Document how to add new modules

- [ ] 67. Final validation and cleanup
  - [ ] 67.1 Run complete test suite
    - Verify all unit tests pass
    - Verify all property tests pass (63 properties)
    - Verify all integration tests pass
    - Verify test coverage meets goals (>80% line, >75% branch)

  - [ ] 67.2 Run Modulith structure verification
    - Verify all module dependencies are correct
    - Verify no circular dependencies
    - Verify Identity module has no dependencies
    - Verify Reporting module has read-only access
    - _Requirements: 48.1, 48.2, 48.3, 48.4, 48.5, 48.6, 48.7, 48.8, 48.9_

  - [ ] 67.3 Code review and cleanup
    - Remove unused imports and dead code
    - Ensure consistent code formatting
    - Verify all TODOs are addressed or documented
    - Verify all magic numbers are replaced with constants

- [ ] 68. Final checkpoint - Phase 1 MVP complete
  - Ensure all 63 property tests pass, all integration tests pass, all modules verified, documentation complete, ask the user if ready for deployment.

## Notes

- Tasks marked with `*` are optional testing tasks and can be skipped for faster MVP delivery
- Each task references specific requirements for traceability
- Property tests validate universal correctness properties from the design document
- Integration tests validate critical transactional flows execute atomically
- Checkpoints ensure incremental validation at the end of each sprint
- All code should follow Spring Boot best practices and Java 21 features
- Use jqwik for property-based testing with minimum 100 iterations per test
- Use Testcontainers for integration tests with PostgreSQL
- All critical operations must be transactional with proper rollback on failure
