# article-service

This project provides a backend service for managing blog articles.

**Status:** Work in progress. GET article by slug, search with pagination, create (POST), update (PUT) and DELETE by slug are implemented and tested. Not production-ready.

## Architecture
The project consists of:
- **PostgreSQL Database** (Liquibase migrations in `src/main/resources/db/` and `./docker-compose.yml`)
- **Quarkus service** for data processing and REST API

The architecture is documented following the arc42 template in [docs/architecture/](docs/architecture/README.md); significant architectural decisions are recorded there in section 9.

## Key Features
- **Article storage** in PostgreSQL (Markdown format)
- **Article search** by text (case-insensitive substring on title) and tags (AND logic)
- **Pagination** for article lists
- **Article retrieval** by exact slug match
- **Article creation** (POST) with auto-generated unique slug
- **Article deletion** by exact slug match
- **Article update** by exact slug match (slug is frozen on rename, URL stays stable)
- **REST API** for content access
- TODO **AI-powered article classification and spell-checking** (on article creation via POST: auto-suggest tags/categories from content, check spelling without altering writing style)
- TODO **Markdown-to-HTML parsing** (converts stored Markdown to HTML before returning it to the client)
- TODO **Container image build** (wire up the generated Dockerfiles in `src/main/docker/` with make targets and documentation)

## Workflow
1. Articles are stored in the database as **Markdown**.
2. Articles are returned to the consumer via REST endpoints.

## Development Process and AI Assistance

This project is developed with the assistance of [Mistral Vibe](https://mistral.ai), a CLI coding agent by Mistral AI. All work is human-directed and human-reviewed: design decisions, review, corrections, and final approval of every change are made by the maintainer. Code is never merged without human oversight.

## Getting Started

For development, this project uses **Quarkus DevServices** which automatically manages a PostgreSQL container — no manual Docker setup needed. For running PostgreSQL standalone (e.g., production mode), use `docker-compose.yml`:

```bash
docker compose up -d
```

### Prerequisites
- Java 21+
- Maven (or use the provided `./mvnw` wrapper)
- Docker or Podman (for DevServices to auto-start PostgreSQL)
- `gettext` (provides `envsubst`, required for `make generate-dev-sql`)
- Node.js 20.19+ (or 22.12+) with npm 10+ — only for `make openapi-lint` (Redocly CLI runs through `npx`)

### Using the Makefile

| Command | Description |
|---------|-------------|
| `make dev` | Start Quarkus in development mode (DevServices auto-starts PostgreSQL) |
| `make build` | Build the project with Maven |
| `make test` | Run unit and integration tests |
| `make openapi-lint` | Lint the generated OpenAPI spec with Redocly (currently fails until authentication is implemented) |
| `make generate-dev-sql` | Generate the DevServices init SQL script |
| `make clean-dev-sql` | Clean up generated SQL files |
| `make reset-db` | Stop containers, delete database data and generated SQL (full reset) |
| `make setup-hooks` | Enable the repo's git hooks (pre-commit runs `spotless:check`) — one-time per clone |

### Quick Start
```bash
# Generate the database init script (required for DevServices)
make generate-dev-sql

# Start development server with hot reload
make dev
```

The application will be available at `http://localhost:8080`. DevServices automatically starts PostgreSQL and applies the database schema via Liquibase.

## Configuration

The service uses environment variables for database credentials. Copy `.env.example` to `.env` in the project root and fill in real values (`.env` is listed in `.gitignore` and must not be committed).

**Dev profile** (used by `make dev`, `make generate-dev-sql`, and `docker-compose.yml`):

| Variable | Description |
|---|---|
| `POSTGRES_PASSWORD` | Password for the PostgreSQL superuser in the Docker container |
| `DEV_ARTICLE_SERVICE_USER_PASSWORD` | Password for the application database user |
| `DEV_LIQUIBASE_USER_PASSWORD` | Password for the Liquibase migration user |

**Prod profile:**

| Variable | Description |
|---|---|
| `PROD_ARTICLE_SERVICE_USER_PASSWORD` | Password for the application database user |
| `PROD_LIQUIBASE_USER_PASSWORD` | Password for the Liquibase migration user |

**Migrations:** Liquibase applies `db/migration/` in every profile. The `dev-data` seed (sample articles/tags from `db/dev/scripts/init-dev-data.sql`) is bound to Liquibase `context="dev"` and runs only in the dev profile (`%dev.quarkus.liquibase.contexts=dev`); prod (`%prod.quarkus.liquibase.contexts=prod`) executes schema migrations only — no seed data.

Example `.env` for development:

```bash
POSTGRES_PASSWORD=postgrespassword
DEV_ARTICLE_SERVICE_USER_PASSWORD=devpassword
DEV_LIQUIBASE_USER_PASSWORD=liquibasepassword
```

## OpenAPI
- [Swagger UI](http://localhost:8080/q/swagger-ui/)
- [OpenAPI Spec](http://localhost:8080/q/openapi)
- [OpenAPI Spec (JSON)](http://localhost:8080/q/openapi?format=json)
- [Domain context for API consumers](docs/api/domain-context.md) — what the spec cannot express:
  slug/title/tag rules, search semantics, error interpretation, completion criteria

### Linting the spec

The OpenAPI document is generated at build time into `target/openapi/` (both `openapi.json` and `openapi.yaml`; configured via `quarkus.smallrye-openapi.store-schema-directory` in `application.properties`). Regenerate it and run the linter with:

```bash
make openapi-lint
```

The target runs [Redocly CLI](https://redocly.com/docs/cli/) version `2.87.0` (pinned in the `makefile`) with the built-in `recommended` ruleset plus one project rule in `redocly.yaml`: `operation-4xx-problem-details-rfc7807: error`, which requires every 4xx response to use `application/problem+json` with `title` and `type` (see ADR-0004).

The check currently fails only because the API has no authentication (`security-defined` errors on every operation). This is deliberate — the rule stays an error until the JWT/OAuth2 task (#14) is implemented, so the lint result reflects the real state of the API. The 404 problem bodies were fixed in #64. Warnings (`operation-operationId`, `no-server-example.com`, `no-invalid-schema-examples`, `operation-4xx-response`) do not fail the check by themselves.

The linter is not wired into the git hooks or CI yet; the hook will be added once authentication exists and the check can pass.

## Sources that were useful
- [Simplified Hibernate ORM with Panache](https://quarkus.io/guides/hibernate-orm-panache)
- [Validation with Hibernate Validator](https://quarkus.io/guides/validation)
- [Configure data sources in Quarkus](https://quarkus.io/guides/datasource)
- [Writing REST Services with Quarkus REST (formerly RESTEasy Reactive)](https://quarkus.io/guides/rest) (incl. [Jackson serialization](https://quarkus.io/guides/rest#json-serialisation))
- [Mapstruct](https://mapstruct.org/)
- [Using OpenAPI and Swagger UI in Quarkus](https://quarkus.io/guides/openapi-swaggerui)
- [Testing Your Application in Quarkus](https://quarkus.io/guides/getting-started-testing)
- [Continuous Testing in Quarkus](https://quarkus.io/guides/continuous-testing)
- [Using liquibase in Quarkus](https://quarkus.io/guides/liquibase)
- [Development and Testing of Quarkus applications using Testcontainers](https://testcontainers.com/guides/development-and-testing-quarkus-application-using-testcontainers)
- [Context and Dependency Injection](https://quarkus.io/guides/cdi)
- [RFC 9457: Problem Details for HTTP APIs](https://www.rfc-editor.org/rfc/rfc9457.html)

## Testing

Run tests using the Makefile or Maven directly:

```bash
make test
# or
./mvnw test
```

This runs all tests via Maven Surefire plugin. Currently there are no separate Maven Failsafe integration tests (no `*IT.java` files or `src/it/` directory). The `<skipITs>true</skipITs>` property in `pom.xml` ensures that if Failsafe integration tests are added in the future, they will be skipped by default.

To run tests with coverage reports:

```bash
./mvnw clean verify
```

Coverage reports are generated at `target/site/jacoco/index.html`.
