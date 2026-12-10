# AGENTS.md — article-service

Global agent rules (user-level AGENTS.md) apply on top of this file; project conventions below override them where they differ.

## Project
- Blog backend: stores all blog articles (Markdown in PostgreSQL)
- Quarkus 3.32.4, Java 21, Maven, groupId `de.idigath`
- Root package: `de.idigath` — all new classes go here, package mirrors directory layout

## Role in the ecosystem (owner-stated)
- Single source of truth for all blog articles.
- Provides CRUD access for external users.
- Current consumer: blog UI via an intermediary (gateway).
- Planned future consumer: AI agents accessing articles directly.

## Layer structure (src/main/java/de/idigath/)
- `entity/` — Panache entities (Article, Source, Tag)
- `service/` — business logic (ArticleService)
- `web/` — REST endpoints (ArticleEndpoint)
- `mapper/` — MapStruct mappers
- `model/` — DTOs/records, ProblemDetail (RFC 9457)
- `exception/` — exception mappers
- `specification/` — OpenAPI definition (`ArticleServiceApp` with `@OpenAPIDefinition`)

## Gotchas (from commit history — intentional decisions, do not "fix")
- Wildcard search in title is intentionally blocked (c2d433a) — do not re-enable.
- Lookup by slug for GET/PUT/DELETE switched from title (787821f) — slug is the resource key; the `/search?text=` endpoint still matches text against the title (substring, case-insensitive).
- Double tag insert fixed (4363e4f) — tag uniqueness is enforced, do not remove the guard.
- ConcurrentModificationException in sources fixed (27312be) — collect new sources separately, add after the loop; never mutate a collection while streaming over it.
- API page parameter is 1-based (c9431bb) — page 1 is the first page, not 0.
- DevServices PostgreSQL runs on port 8085, app on 8080 (8b59c14) — avoids port clash with docker-compose.
- Slug, id and timestamps are read-only in DTOs (5a8e266) — client cannot set them on POST/PUT.
- No duplicate `@Transactional` on service methods (dba9057) — one per method is enough.
- OpenAPI lint is intentionally red until auth (#14); do not silence `security-defined` or the RFC 9457 rule (ADR-0003, ADR-0004).
- Search page size and Hibernate batch fetch are coupled: `ArticleService.SEARCH_PAGE_SIZE` (10) must not exceed `quarkus.hibernate-orm.fetch.batch-size` (16, pinned explicitly in `application.properties`; Quarkus would default to 16 anyway). Measured 2026-12-09 on SQL logs: tags load in one batched `article_id = any (?)` query per page, no per-article loads — so "N+1 on tags in `/search`" is a false positive while batch size covers the page. Lowering batch size or raising the page size beyond it brings the N+1 back.

## Where to look (key call chains, central classes)
- REST API: `web/ArticleEndpoint.java` → `service/ArticleService.java` → `entity/Article.java` (Panache)
- Service logic: `service/ArticleService.java` (all business operations)
- DB schema: `src/main/resources/db/migration/V1..V5`
- arc42 docs: `docs/architecture/`
- API domain context: `docs/api/domain-context.md` — semantics the OpenAPI spec cannot express; verified 2026-12-10 against a running instance, update it together with README/arc42 on any public-behavior change
- OpenAPI spec: generated at `/q/openapi`, definition in `specification/ArticleServiceApp.java`; also stored at build in `target/openapi/` and linted by `make openapi-lint` (ADR-0003/0004)

## Conventions
- Case-insensitive exact match for title; slug lookup is exact and case-sensitive (slugs are stored lowercase, any other casing returns 404 — verified 2026-12-10)
- Errors — RFC 9457 Problem Details (`application/problem+json`)
- Liquibase migrations: `src/main/resources/db/migration/V1..V5`, validate-only in prod
- Dev: Quarkus DevServices (PostgreSQL container automatic); prod: docker-compose.yml + explicit migration run
- Makefile entry point: `make build|dev|test|openapi-lint|reset-db|setup-hooks`
- Pre-commit hook: spotless:check (`.githooks/`)
- Tests: ArchUnit (`ArchitectureTest`), JaCoCo coverage gate 70%
- `.env` for secrets (gitignored), `.env.example` — template
