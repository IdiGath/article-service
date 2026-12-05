# 09 Architectural Decisions

Architecture Decision Records (ADRs) for article-service. Records are
immutable: supersede a decision with a new ADR instead of editing an old one.

## ADR-0001 — Use Quarkus 3.32.4 on Java 21 as the application framework

- **Status:** accepted
- **Date:** 2026-11-01

**Context.** Greenfield REST service in front of PostgreSQL. The project was
initialized as a Spring Boot skeleton (commit `072e4b8`, 2025-09-26) and the
skeleton was replaced with a Quarkus one (commit `9c3f051`, 2026-03-24).

**Decision.** Quarkus 3.32.4 (`quarkus.platform.version`, packaging `quarkus`)
on Java 21. Rationale: DevServices auto-provisions `postgres:18` in dev,
Liquibase runs at startup, build-time processing keeps startup/memory low and
leaves a native-image path open (Failsafe is configured with
`native.image.path`).

**Consequences.**
- Positive: Quarkus REST + Jackson for the API, Panache for persistence,
  schema validation (`database.generation=validate`), OpenAPI/Swagger UI built
  in, hot reload via `make dev`.
- Trade-offs: Quarkus REST (RESTEasy Reactive) and Panache idioms differ from
  Spring MVC / Spring Data; smaller ecosystem than Spring Boot for edge
  concerns.

## ADR-0002 — M2M security via OAuth2 client_credentials with mTLS client authentication through identity-provider

- **Status:** accepted (implementation pending)
- **Date:** 2026-11-01

**Decision.** Service-to-service calls are secured with OAuth2
`client_credentials`. The client (blog-gateway) authenticates to
identity-provider's `/oauth2/token` via **mTLS** (RFC 8705) — certificate-based
client authentication instead of `client_secret_basic`. identity-provider
issues signed JWT bearer tokens with scopes; article-service acts as a
**resource server** and validates tokens via `/oauth2/jwks`.

**Current state.** article-service has **no authentication at all**.
identity-provider currently implements `client_secret_basic` and will be
extended to mTLS when security is implemented.

**Consequences.**
- Each service needs certificate/keystore management.
- identity-provider becomes a hard runtime dependency for token issuance and JWKS.
- mTLS remains a client-authentication method *within* OAuth2, not a separate
  protocol; the grant stays `client_credentials` and tokens stay JWT bearer.

## ADR-0003 — Lint the generated OpenAPI spec with Redocly CLI; keep the check red until authentication exists

- **Status:** accepted (amended by ADR-0004)
- **Date:** 2026-12-04

**Context.** The OpenAPI document is the API contract for blog-gateway and a
future consumer (AI agents). A syntactically valid spec is not necessarily
understandable: descriptions may be empty or generic, operationIds may be
missing, error responses may be undeclared. The spec is generated from JAX-RS
annotations, so its quality is the quality of those annotations. A linter makes
forgotten requirements visible.

**Decision.**
- The spec is stored at build time in `target/openapi/`
  (`quarkus.smallrye-openapi.store-schema-directory`), both JSON and YAML.
- Linting uses Redocly CLI `2.87.0`, pinned in the `makefile`, with the built-in
  `recommended` ruleset and no `redocly.yaml` overrides.
- The single entry point is `make openapi-lint` (rebuild the spec, then lint it).
- No CI: this is a hobby project and infrastructure is out of scope for now. No
  git hook until the check can pass (see below).
- `security-defined` remains an error. No ignore file, no severity override:
  while the API has no authentication (ADR-0002 pending), the lint result is
  intentionally red.

**Alternatives.** Spectral — same category, deferred; not evaluated in depth.
No linting — leaves spec regressions invisible. CI or pre-commit gate now —
would either block every commit or require silencing the security rule, hiding
a real gap.

**Consequences.**
- Node.js/npm becomes a dev prerequisite for `make openapi-lint` only (Redocly
  runs via `npx`); it is not part of the service artifact.
- The check cannot gate commits or CI until ADR-0002 is implemented; adding the
  hook is deferred until then.
- The `recommended` ruleset catches formal gaps, not semantic ones. It does not
  flag, for example, the empty `content` of the 201/200 responses or the 404
  responses without an RFC 9457 body; human review remains necessary.
- Redocly version bumps are deliberate: the version is pinned in the `makefile`.

## ADR-0004 — Enable the RFC 9457 4xx lint rule in a minimal Redocly config

- **Status:** accepted
- **Date:** 2026-12-05

**Context.** ADR-0003 chose the `recommended` ruleset and no configuration
file. Manual review found that 404 responses carry no RFC 9457 body while 400
and 504 do; `recommended` does not check problem details on 4xx responses. A
ready-made Redocly rule exists: `operation-4xx-problem-details-rfc7807`
(default `off` in `recommended`), which requires `application/problem+json`
with `title` and `type` for every 4xx response.

**Decision.** Add a minimal `redocly.yaml` that extends `recommended` and sets
`operation-4xx-problem-details-rfc7807: error`. This amends ADR-0003: a lint
configuration may contain rules; the "no `redocly.yaml`" part of ADR-0003 is
superseded. `security-defined` remains an error and is not overridden.

**Consequences.**
- 404 responses without a problem body fail `make openapi-lint`; fixed for GET,
  PUT and DELETE in task #64 (2026-12-05), the rule now guards against
  regression.
- 5xx responses are not covered by this rule; 504 already returns problem+json.
- The rule checks the media type and the presence of `title`/`type`, not the
  semantic quality of the error body.
