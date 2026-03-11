# Database Configuration

## Overview

The ERP system uses PostgreSQL as its database with HikariCP as the connection pool manager.

## Configuration Details

### Datasource Settings

The database connection is configured in `application.yml` with support for environment variables:

- **URL**: `${DATABASE_URL:jdbc:postgresql://localhost:5432/erp_db}`
- **Username**: `${DATABASE_USERNAME:erp_user}`
- **Password**: `${DATABASE_PASSWORD:erp_password}`

### HikariCP Connection Pool

The connection pool is configured with the following settings:

- **Maximum Pool Size**: 20 connections
- **Minimum Idle**: 5 connections
- **Connection Timeout**: 30 seconds (30000ms)
- **Idle Timeout**: 10 minutes (600000ms)
- **Max Lifetime**: 30 minutes (1800000ms)

## Environment Variables

You can override the default database configuration using environment variables:

```bash
export DATABASE_URL=jdbc:postgresql://your-host:5432/your_database
export DATABASE_USERNAME=your_username
export DATABASE_PASSWORD=your_password
```

## Default Values

If environment variables are not set, the system will use these defaults:

- **Host**: localhost
- **Port**: 5432
- **Database**: erp_db
- **Username**: erp_user
- **Password**: erp_password

## Requirements

This configuration satisfies **Requirement 46.1** from the ERP system specification:
- PostgreSQL database connection with Hikari connection pool
- Configurable via environment variables
- Production-ready pool settings (max 20, min 5)
