# Java 25 and Spring Boot 4 Development Rules

## Technology Stack

Use:

- Java 25 LTS
- Spring Boot 4
- JTE Templates
- Spring Framework 7
- Spring Security
- Maven
- Jakarta EE APIs where required by Spring Boot 4

## Java Development

- Use modern Java 25 language features where they improve readability and maintainability.
- Prefer constructor-based dependency injection.
- Use immutable objects where practical.
- Use records for suitable immutable data structures.
- Apply proper exception handling.
- Avoid unnecessary static state.
- Follow Java naming conventions.
- Use Optional appropriately and avoid unnecessary Optional fields.
- Use try-with-resources for resource management.
- Avoid raw types and unchecked operations.

## Spring Boot Architecture

- Follow established Spring Boot conventions.
- Separate controllers, services, repositories and domain logic.
- Keep controllers thin.
- Put business logic in service classes.
- Use constructor injection instead of field injection.
- Use DTOs for external request and response structures where appropriate.
- Use Jakarta Bean Validation for input validation.
- Use appropriate HTTP status codes.
- Avoid exposing internal entities directly through REST APIs.
- Prefer configuration through application.yml.
- Use profiles for environment-specific configuration.

## Spring Security

- Follow Spring Security 7 best practices.
- Use role-based authorization.
- Apply authorization checks on the server side.
- Never rely exclusively on frontend authorization.
- Protect against CSRF where applicable.
- Never hardcode passwords, secrets or API keys.

## Testing

- Write unit tests for business logic.
- Write integration tests for important application workflows.
- Use JUnit 6 and appropriate Spring Boot testing facilities.
- Test security-sensitive functionality.
- Verify error handling and validation.
