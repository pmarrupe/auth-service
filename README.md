# Auth Service

A simple Spring Boot authentication service that supports user registration, login
verification, and user deletion. It uses Spring Data JPA with an in-memory H2
database and stores passwords using BCrypt.

## Tech Stack

- Java 17
- Spring Boot 3.3.x
- Spring Web, Spring Data JPA, Spring Security
- H2 (in-memory database)

## Requirements

- Java 17+
- Maven 3+

## Run Locally

```bash
mvn spring-boot:run
```

The service starts on `http://localhost:8080`.

## Build

```bash
mvn clean package
```

## Configuration

Default configuration is in `src/main/resources/application.yml`:

- H2 in-memory database (`jdbc:h2:mem:testdb`)
- Hibernate DDL auto update
- SQL logging enabled

## H2 Console

The H2 console is enabled at:

`http://localhost:8080/h2-console`

Connection details:

- JDBC URL: `jdbc:h2:mem:testdb`
- User: `sa`
- Password: (empty)

## API Endpoints

Base path: `/api/users`

- `POST /register`  
  Params: `username`, `password`
- `POST /login`  
  Params: `username`, `password`
- `DELETE /{username}`  
  Deletes the user by username

### Example Requests

```bash
curl -X POST "http://localhost:8080/api/users/register?username=alice&password=secret"
```

```bash
curl -X POST "http://localhost:8080/api/users/login?username=alice&password=secret"
```

```bash
curl -X DELETE "http://localhost:8080/api/users/alice"
```

## Security Note

Spring Security is on the classpath. By default, Spring Boot enables HTTP Basic
authentication with a generated password printed in the startup logs. If you
want unauthenticated access, add a security configuration to permit these
endpoints.

