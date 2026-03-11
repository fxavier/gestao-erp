# Flyway Database Migration Configuration

## Overview

This document describes the Flyway database migration configuration for the ERP system, satisfying requirements 46.1-46.4 from the specification.

## Configuration

Flyway is configured in `application.yml` with the following settings:

```yaml
spring:
  flyway:
    enabled: true
    baseline-on-migrate: true
    locations: classpath:db/migration
    validate-on-migrate: true
```

### Configuration Details

- **enabled: true** - Flyway is enabled and will run automatically on application startup (Requirement 46.1, 46.2)
- **baseline-on-migrate: true** - Allows Flyway to baseline an existing database on first migration (Requirement 46.2)
- **locations: classpath:db/migration** - Migration scripts are located in `src/main/resources/db/migration`
- **validate-on-migrate: true** - Validates migration checksums to detect unauthorized changes (Requirement 46.3)

## Migration Directory Structure

Migration scripts are stored in:
```
erp-application/src/main/resources/db/migration/
```

## Migration Naming Convention

Flyway migration files must follow the naming pattern:
```
V<version>__<description>.sql
```

Examples:
- `V001__create_identity_tables.sql`
- `V002__create_crm_tables.sql`
- `V003__create_catalog_tables.sql`

## Migration History

Flyway automatically records migration history in the `flyway_schema_history` table in the database (Requirement 46.4). This table tracks:
- Version number
- Description
- Script name
- Checksum
- Execution time
- Success status

## Startup Behavior

### Successful Migration
When all migrations execute successfully, the application starts normally.

### Failed Migration
If a migration fails, Flyway will:
1. Mark the migration as failed in `flyway_schema_history`
2. Prevent the application from starting (Requirement 46.5)
3. Log detailed error information

The application will not start until the migration issue is resolved.

## Validation

Flyway validates migrations on every startup by:
1. Checking that applied migrations haven't been modified (checksum validation)
2. Ensuring migrations are applied in order
3. Detecting missing migrations

If validation fails, the application will not start.

## Dependencies

Flyway is included via Maven dependency in `pom.xml`:

```xml
<dependency>
    <groupId>org.flywaydb</groupId>
    <artifactId>flyway-core</artifactId>
</dependency>
```

The version is managed by Spring Boot's dependency management.

## Testing

In the test profile (`application-test.yml`), Flyway is disabled:

```yaml
spring:
  flyway:
    enabled: false
```

This allows tests to use Hibernate's `ddl-auto: create-drop` for faster test execution with Testcontainers.

## Requirements Satisfied

This configuration satisfies the following requirements from the ERP system specification:

- **Requirement 46.1**: Flyway is used for database migration management ✅
- **Requirement 46.2**: Database migrations are applied automatically on application startup ✅
- **Requirement 46.3**: Migration checksums are validated to detect unauthorized changes ✅
- **Requirement 46.4**: Migration history is recorded in the database ✅
- **Requirement 46.5**: Application prevents startup if a migration fails ✅ (default Flyway behavior)

## Next Steps

As database schema migrations are created in subsequent tasks (starting with task 2.1), they will be placed in the `db/migration` directory and automatically applied by Flyway on application startup.
