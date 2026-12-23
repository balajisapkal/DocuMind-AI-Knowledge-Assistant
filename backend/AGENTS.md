# Backend (Spring Boot)

Java 17, Spring Boot 3.5, Maven, Spring Data JPA, Flyway, MySQL 8.

## Structure (`com.documind`)

- `controller` HTTP only, no business logic
- `service` business rules and transactions
- `repository` Spring Data interfaces
- `entity` JPA classes, never returned by controllers
- `dto` request and response records
- `client` calls to the RAG service
- `security` JWT creation, filter rules, 401/403 responses
- `logging` masks personal data in every log line
- `validation` custom Bean Validation constraints
- `config`, `exception` cross-cutting setup and error handling

## Conventions

- Constructor injection. DTOs are records with Bean Validation annotations.
- Throw `ApiException` for expected failures; `GlobalExceptionHandler` formats them.
- Every endpoint needs a JWT unless `SecurityConfig` lists it as public.
- Get the user ID with `@CurrentUserId UUID userId`. Load user data only by ID and owner; answer 404 otherwise.
- Do not hold a transaction open while calling the RAG service.
- Records that hold secrets override `toString()` to hide them.
- Schema changes are new Flyway files `V<n>__description.sql`. Never edit an applied one.
- Keep migrations valid for MySQL 8 and H2 in MySQL mode (used by tests).
- Test names: `method_condition_result`. Use `@ActiveProfiles("test")` for context tests.

## Commands

- `mvn test`
- `mvn spring-boot:run` (reads `../.env`)
