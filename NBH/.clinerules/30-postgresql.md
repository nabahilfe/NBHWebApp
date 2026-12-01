
# PostgreSQL 18 Development Rules

## Technology

Use PostgreSQL 18 and follow its current SQL standards and best practices.

## SQL and Database Design

- Write clean, readable and maintainable SQL.
- Use appropriate data types.
- Define primary keys and foreign keys explicitly.
- Add indexes based on actual query patterns.
- Avoid unnecessary indexes.
- Use constraints to enforce data integrity.
- Use transactions for operations that must be atomic.
- Avoid N+1 query problems.
- Analyze expensive queries using EXPLAIN and EXPLAIN ANALYZE where appropriate.

## Spring Data and Persistence

- Follow the persistence approach already established in the project.
- Use parameterized queries.
- Avoid SQL injection vulnerabilities.
- Pay attention to transaction boundaries.
- Avoid loading unnecessary data.
- Consider lazy loading and eager loading carefully.

## Database Migrations

- Never modify an existing migration that has already been applied in a shared environment.
- Create new migrations for schema changes.
- Ensure migrations are repeatable in the intended deployment process.
- Consider backward compatibility when changing database structures.

## Multi-Tenancy

- Respect the existing schema-based multi-tenancy architecture.
- Each tenant must access only its own database schema.
- Never assume that the default PostgreSQL schema is the correct tenant schema.
- Ensure tenant context is correctly established and cleared for every request.
- Prevent cross-tenant data access.
- Consider connection pooling and transaction management carefully.
