# article-service API domain context

**Date:** 2026-12-10
**Status:** describes the service as implemented today; verified against a running instance (Quarkus dev + DevServices) on the date above.

This document explains domain semantics that the OpenAPI document cannot express. The
machine-readable contract — field types, required flags, HTTP status codes, operationIds — lives
in the generated OpenAPI spec (`/q/openapi`). This file adds what the schema cannot say: what the
terms mean, which rules the service enforces, what a `404` or `409` does **not** tell you, and what
counts as a successful operation.

Update this document whenever the behavior below changes. If it disagrees with the running
service, the service is right and the document is a bug.

## 1. Scope

article-service is the single source of truth for blog articles: it stores articles as Markdown in
PostgreSQL and exposes CRUD over REST at `/api/articles`.

- Current consumer: blog-gateway (planned; not yet implemented). The frontend talks only to the
  gateway.
- Planned future consumer: AI agents reading articles directly.
- **No authentication is implemented yet** (ADR-0002 pending). Do not assume that a token is
  required or checked today; anyone reaching the port can read and write.

## 2. Terms

| Term | Meaning |
|---|---|
| Article | A blog post. Owns its content and metadata; addressed in URLs by `slug`. |
| `slug` | Public, URL-friendly identifier used in `/api/articles/{slug}`. Derived from the title on creation and **immutable afterwards**. Lowercase. |
| `title` | Human-readable article name. Unique case-insensitively. |
| `textContent` | The article body as **Markdown**, returned verbatim — the service performs no HTML rendering. Loaded lazily for list operations, so it is absent from previews. |
| Source | A citation entry that belongs to exactly one article (title, URL, citation). Identity within an article is its URL. |
| Tag | Shared label, many-to-many with articles. A tag is not owned by any article: it outlives article deletion until nothing references it. |
| Preview | List entry of an article without `textContent` and without `sources`. |
| Overview | Search response: previews plus pagination metadata (`totalArticles`, `currentPage`, `totalPages`). |
| Page | 1-based page number. Page size is fixed at 10. |
| `id` | Internal database identifier. It is **not** part of any API payload; clients only ever use `slug`. |

## 3. Rules

### 3.1 Identity and uniqueness

- **`slug` generation (POST):** lowercase the title, collapse every run of characters that are
  neither letters nor digits into a single `-`, trim leading/trailing `-`. A title with no letters
  or digits falls back to `article`. If the result is already taken, a numeric suffix is appended:
  `my-title`, `my-title-2`, `my-title-3`, …
- **`slug` is frozen.** Renaming an article via PUT changes `title` but never `slug`; external
  links stay valid. There is no API operation to change a slug.
- **`slug` lookup is exact and case-sensitive.** `GET /api/articles/My-Post` returns 404 even when
  `my-post` exists.
- **`title` is unique case-insensitively** (index `uq_articles_title_ci`). Creating an article
  with a taken title — in any letter case — returns `409`.
- **`tag.name` is unique case-insensitively** (index `uq_tags_ci`). Tags are reused across
  articles: a differently-cased name resolves to the existing tag, whose original casing is kept
  in responses. Tag names in one payload that differ only by case collapse into one.
- **Sources have no global identity.** Within an article they are matched by exact URL on update.
- Field limits that carry domain meaning: `title` ≤ 255; `summary` ≤ 500; `logoUrl` ≤ 255;
  `source.title` and `source.url` ≤ 255; `tag.name` ≤ 100; `citation` and `textContent` are
  unbounded text.

### 3.2 Create — `POST /api/articles`

- Returns `201` with the created article in the body and an absolute `Location` header pointing to
  `/api/articles/{slug}`.
- The server generates `slug`, `createdAt`, `updatedAt`. Those fields are read-only: values sent by
  the client are ignored.
- `sources` and `tags` must be present but may be empty arrays.
- Tags are created on first use or reused case-insensitively; a tag is never duplicated because of
  letter case.
- A taken title returns `409` with `constraint: "uq_articles_title_ci"`.

### 3.3 Read — `GET /api/articles/{slug}`

- Returns `200` with the full article: `title`, `slug`, `logoUrl`, `summary`, `textContent`
  (Markdown), `createdAt`, `updatedAt`, `sources`, `tags`.
- Timestamps are server-local time (no timezone offset in the payload).
- Returns `404` when no article has exactly this lowercase slug.

### 3.4 Update — `PUT /api/articles/{slug}`

- Full replacement of the mutable fields. `slug` stays unchanged, `createdAt` is preserved,
  `updatedAt` is refreshed. Returns `200` with the updated article and a `Last-Modified` header.
- **Sources are matched by exact URL:** an unchanged URL keeps its source and id, a new URL creates
  a source, a URL missing from the payload is removed.
- **Tags are replaced as a set:** tags absent from the payload are unlinked from the article but
  are not deleted from the tag pool.
- **Last write wins.** There is no `ETag`, no `If-Match`/`If-None-Match`, and no optimistic
  locking: two concurrent PUTs on the same article silently overwrite each other. `Last-Modified`
  is informational; the service does not evaluate conditional headers.
- A `404` means the slug was not found. A `409` means the new title is taken by another article.

### 3.5 Delete — `DELETE /api/articles/{slug}`

- Returns `204` on success, `404` when the slug is unknown.
- **Irreversible:** there is no trash and no restore operation. The article's sources are deleted
  with it; its tags remain in the tag pool.
- Deleting an already deleted article returns `404`.

### 3.6 Search — `GET /api/articles/search`

Query parameters:

| Parameter | Semantics |
|---|---|
| `text` | Case-insensitive **substring of the title only**. `%` and `_` are literal characters, not wildcards. `summary`, `textContent` and sources are never searched. |
| `tag` | Repeatable. An article matches only if it has **all** given tags (AND). Each tag is matched **exactly**, case-insensitively: `tag=prob` does not match `ProbeTag`. Blank and duplicate values are ignored; absent means no tag filter. |
| `page` | 1-based. `null` or non-positive returns the first page. Page size is fixed at 10. |

Response: `articleList` with previews (`title`, `slug`, `logoUrl`, `summary`, `createdAt`, `tags`),
`totalArticles`, `currentPage`, `totalPages`. No match is not an error: the response is `200` with
an empty `articleList`, `totalArticles: 0` and `totalPages: 1`.

**Result order is not guaranteed.** The query has no `ORDER BY`; do not assume newest-first, and do
not assume that the same order repeats across pages or requests.

## 4. Errors

All error bodies are RFC 9457 problem details with `Content-Type: application/problem+json`:
`type`, `title`, `status`, `detail`, `instance`, plus flattened extension members — `errors`
(400 validation, one `"field: message"` entry per violation) and `constraint` (409, the violated
index name).

| `type` suffix | Status | Meaning |
|---|---|---|
| `malformed-request` | 400 | The body is not valid JSON. |
| `validation-failed` | 400 | The body parsed but failed Bean Validation; details in `errors`. |
| `not-found` | 404 | The requested URL is not available (see the ambiguity note below). |
| `conflict` | 409 | A unique constraint was violated; `constraint` names it. |
| `query-timeout` | 504 | The database did not answer within the statement timeout (5000 ms in prod). Retrying is safe; if it repeats, narrow the search. |

Notes that matter for a consumer:

- **`404` is ambiguous by design.** The same `not-found` type is returned for a missing article
  and for an unmatched route; only the free-text `detail` differs. Do not parse `detail` and do not
  infer domain state from a 404 — treat it as "this exact URL is not available".
- **`409` tells you which rule fired**, not which article conflicts. `uq_articles_title_ci` means
  another article already has this title; `uq_articles_slug` is a rare race the server resolves as
  a conflict instead of retrying.
- **Any other persistence failure** is returned as a bare `500` without a problem body.

## 5. Completion criteria

| Operation | Success means |
|---|---|
| `addNewArticle` | `201`, `Location` header present, body carries the generated `slug` and timestamps. |
| `getArticle` | `200`, body contains `textContent` and `sources` — not just the preview fields. |
| `editArticle` | `200`, `slug` equals the one in the request, `updatedAt` is not older than before. |
| `deleteArticle` | `204`, and a subsequent GET of the same slug returns `404`. |
| `searchArticle` | `200`, `totalArticles` matches the applied filters, `currentPage` echoes the requested page (1 when none was given). |

## 6. Not implemented / known gaps

Feature-level TODOs (AI classification and spell-check, Markdown-to-HTML rendering, container
image build) are tracked in one place — [README → Key Features](../../README.md#key-features).
Below are the behavioral limitations a consumer must account for.

- **No authentication or authorization** (ADR-0002 pending): read and write access is open to
  anyone who reaches the port.
- **No conditional requests and no optimistic locking** — PUT is last-write-wins.
- **Search covers titles only**; there is no full-text or semantic search over `textContent`.
- **`404` does not distinguish** a missing article from a missing route (see §4).
- **Javadoc discrepancy:** `Article.findByTitleAndTags` claims partial tag matches; the
  implementation (and this document) uses exact case-insensitive equality.
- **OpenAPI schema defect:** the `ProblemDetail` schema declares `extensions` as a nested property,
  while runtime responses are flattened. Trust runtime bodies, not that schema shape.

## 7. Where the contract lives

- OpenAPI spec: `/q/openapi` (JSON: `?format=json`), Swagger UI at `/q/swagger-ui`; the build
  stores both formats in `target/openapi/` and `make openapi-lint` lints the generated document
  (ADR-0003, ADR-0004).
- README — the single source for the feature and TODO lists.
- `docs/architecture/` — arc42 architecture documentation; §9 holds the ADRs.
- This document — supplement, not a replacement for the OpenAPI spec.
