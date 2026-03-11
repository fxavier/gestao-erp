# ERP System

Production-ready ERP back-end system built as a modular monolith using Spring Boot, Spring Modulith, and PostgreSQL.

## Overview

This system manages commercial and financial operations including:
- Multi-company support with data isolation
- Customer and supplier management
- Item catalog with stock control
- Sales document lifecycle with certification
- Purchase orders and receipts
- Accounts receivable and payable ledgers
- Treasury operations (real movements and forecasts)
- Comprehensive reporting and compliance

## Technology Stack

- **Language**: Java 21
- **Framework**: Spring Boot 3.2+
- **Architecture**: Spring Modulith for modular monolith structure
- **Database**: PostgreSQL 15+
- **ORM**: Spring Data JPA with Hibernate
- **Migration**: Flyway for database version control
- **Security**: Spring Security with JWT authentication
- **API**: REST with Spring Web MVC
- **Testing**: JUnit 5, Mockito, jqwik (property-based testing), Testcontainers

## Module Structure

The system is organized into distinct modules with enforced boundaries:

```
com.erp
├── identity          // Authentication, users, roles, permissions (no dependencies)
├── crm               // Customers, price tables, sales reps (depends on: identity)
├── catalog           // Items, stock balances, movements (depends on: identity)
├── sales             // Sales documents, certification (depends on: identity, crm, catalog, arap, treasury)
├── purchasing        // Suppliers, purchase orders, receipts (depends on: identity, catalog, arap, treasury)
├── arap              // AR/AP ledgers, receipts, payments (depends on: identity)
├── treasury          // Cash/bank accounts, movements, forecasts (depends on: identity)
└── reporting         // Reports, exports, compliance (read-only access to all)
```

### Module Dependencies

- **Identity**: Foundation layer with no dependencies
- **CRM & Catalog**: Depend only on Identity
- **Sales & Purchasing**: Depend on Identity, domain modules, ARAP, and Treasury
- **ARAP & Treasury**: Depend only on Identity
- **Reporting**: Read-only access to all modules

These rules are enforced at compile time using Spring Modulith and verified with tests.

## Prerequisites

- Java 21 or higher
- Maven 3.8+
- PostgreSQL 15+
- Docker (optional, for running PostgreSQL in container)

## Getting Started

### 1. Clone the repository

```bash
git clone <repository-url>
cd erp-system
```

### 2. Set up PostgreSQL database

#### Option A: Using Docker

```bash
docker run --name erp-postgres \
  -e POSTGRES_DB=erp_db \
  -e POSTGRES_USER=erp_user \
  -e POSTGRES_PASSWORD=erp_password \
  -p 5432:5432 \
  -d postgres:15
```

#### Option B: Local PostgreSQL installation

Create a database and user:

```sql
CREATE DATABASE erp_db;
CREATE USER erp_user WITH PASSWORD 'erp_password';
GRANT ALL PRIVILEGES ON DATABASE erp_db TO erp_user;
```

### 3. Configure application properties

Update `erp-application/src/main/resources/application.yml` with your database credentials if different from defaults.

For production, set the JWT secret as an environment variable:

```bash
export JWT_SECRET=your-secure-secret-key-minimum-256-bits
```

### 4. Build the project

```bash
mvn clean install
```

### 5. Run the application

```bash
cd erp-application
mvn spring-boot:run
```

The application will start on `http://localhost:8080`

## Testing

### Run all tests

```bash
mvn test
```

### Run specific test categories

**Unit tests only:**
```bash
mvn test -Dtest="*Test"
```

**Property-based tests only:**
```bash
mvn test -Dtest="*PropertiesTest"
```

**Integration tests with Testcontainers:**
```bash
mvn test -Dtest="*IntegrationTest"
```

**Module structure verification:**
```bash
mvn test -Dtest="ModulithStructureTest"
```

### Test Coverage

The project uses a dual testing approach:

1. **Unit Tests**: Specific examples, edge cases, error conditions
2. **Property-Based Tests**: Universal properties verified across many inputs using jqwik

Property tests run with minimum 100 iterations and reference design document properties.

## Database Migrations

Flyway manages database schema versions. Migrations are located in:
```
erp-application/src/main/resources/db/migration/
```

### Migration naming convention

```
V{version}__{description}.sql
```

Examples:
- `V001__create_identity_tables.sql`
- `V002__create_crm_tables.sql`
- `V003__create_catalog_tables.sql`

### Running migrations

Migrations run automatically on application startup. To run manually:

```bash
mvn flyway:migrate
```

### Other Flyway commands

```bash
mvn flyway:info      # Show migration status
mvn flyway:validate  # Validate migrations
mvn flyway:clean     # Clean database (development only!)
```

## API Documentation

The system provides RESTful APIs for all modules. Key endpoints:

### Authentication
- `POST /api/auth/login` - Authenticate and receive tokens
- `POST /api/auth/refresh` - Refresh access token
- `POST /api/auth/logout` - Revoke refresh token

### Customers (CRM)
- `GET /api/customers` - List customers
- `POST /api/customers` - Create customer
- `PUT /api/customers/{id}` - Update customer

### Items (Catalog)
- `GET /api/items` - List items
- `POST /api/items` - Create item
- `GET /api/stock/balances` - Query stock balances

### Sales
- `GET /api/sales/documents` - List sales documents
- `POST /api/sales/documents` - Create sales document
- `POST /api/sales/documents/{id}/certify` - Certify document

(Full API documentation will be available via Swagger/OpenAPI in future sprints)

## Security

### JWT Authentication

The system uses JWT tokens for authentication:
- **Access Token**: 15-minute expiration, used for API requests
- **Refresh Token**: 7-day expiration, used to obtain new access tokens

### Role-Based Access Control

Users are assigned roles with specific permissions:
- `SALES_DOC_CREATE`, `SALES_DOC_CERTIFY`
- `STOCK_ADJUST`
- `PURCHASE_APPROVE_PAYMENT`
- `AR_RECEIPT_ISSUE`, `AP_PAYMENT_ISSUE`
- `TREASURY_RECONCILE`
- `COMPLIANCE_SAFT_EXPORT`

## Architecture Principles

1. **Simplicity**: Explicit, straightforward implementations
2. **Modularity**: Clear module boundaries enforced at compile time
3. **Transactional Correctness**: Critical operations execute atomically
4. **Optimistic Locking**: Prevent concurrent modification conflicts
5. **Event-Driven**: Use in-process application events for cross-module reactions
6. **No Overengineering**: Avoid unnecessary patterns and abstractions

## Project Structure

```
erp-system/
├── pom.xml                          # Root POM with dependency management
├── README.md                        # This file
└── erp-application/                 # Main application module
    ├── pom.xml                      # Application dependencies
    ├── src/
    │   ├── main/
    │   │   ├── java/com/erp/
    │   │   │   ├── ErpApplication.java
    │   │   │   ├── identity/        # Identity module
    │   │   │   ├── crm/             # CRM module
    │   │   │   ├── catalog/         # Catalog module
    │   │   │   ├── sales/           # Sales module
    │   │   │   ├── purchasing/      # Purchasing module
    │   │   │   ├── arap/            # ARAP module
    │   │   │   ├── treasury/        # Treasury module
    │   │   │   └── reporting/       # Reporting module
    │   │   └── resources/
    │   │       ├── application.yml
    │   │       ├── application-test.yml
    │   │       └── db/migration/    # Flyway migrations
    │   └── test/
    │       └── java/com/erp/
    │           ├── ErpApplicationTests.java
    │           └── modulith/
    │               └── ModulithStructureTest.java
    └── target/                      # Build output
```

## Development Guidelines

### Code Style

- Follow Java naming conventions
- Use meaningful variable and method names
- Keep methods small and focused
- Write self-documenting code with minimal comments
- Use Java 21 features (records, pattern matching, etc.)

### Testing Guidelines

- Write both unit tests and property-based tests
- Unit tests for specific examples and edge cases
- Property tests for universal invariants
- Use Testcontainers for integration tests
- Aim for >80% line coverage on service layer

### Module Guidelines

- Each module is a Java package with `package-info.java`
- Define allowed dependencies in `@ApplicationModule` annotation
- Use application events for cross-module communication
- Never directly call services from other modules (use events)
- Keep module APIs minimal and well-defined

## Contributing

1. Create a feature branch from `main`
2. Implement changes following the guidelines
3. Write tests (unit + property-based)
4. Ensure all tests pass: `mvn test`
5. Verify module structure: `mvn test -Dtest=ModulithStructureTest`
6. Submit a pull request

## License

[Add your license information here]

## Support

For questions or issues, please contact [add contact information].
