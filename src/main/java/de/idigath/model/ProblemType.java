package de.idigath.model;

import java.util.Map;

/**
 * The problem types this API emits as RFC 9457 problem details. Each type has a stable {@code type}
 * URI and a {@code title} that is reused for every occurrence of the type (RFC 9457, Section 3.1:
 * the title SHOULD NOT change from occurrence to occurrence of the same problem type).
 */
public enum ProblemType {
    /** The request body is not well-formed JSON (HTTP 400). */
    MALFORMED_REQUEST("malformed-request", "Malformed Request Body"),
    /**
     * The request body failed Bean Validation (HTTP 400); the invalid fields are listed in the
     * {@code errors} extension member.
     */
    VALIDATION_FAILED("validation-failed", "Validation Failed"),
    /** No resource exists for the given identifier (HTTP 404). */
    NOT_FOUND("not-found", "Resource Not Found"),
    /**
     * A unique constraint was violated (HTTP 409); the conflicting constraint is in the {@code
     * constraint} extension member.
     */
    CONFLICT("conflict", "Resource Conflict"),
    /** The database did not answer within the configured statement timeout (HTTP 504). */
    QUERY_TIMEOUT("query-timeout", "Database Query Timeout");

    private static final String TYPE_BASE_URI = "https://idigath.de/problems/";

    private final String type;
    private final String title;

    ProblemType(String slug, String title) {
        this.type = TYPE_BASE_URI + slug;
        this.title = title;
    }

    /**
     * The {@code type} member of problems of this kind.
     *
     * @return the absolute type URI, never {@code null}
     */
    public String type() {
        return type;
    }

    /**
     * The {@code title} member of problems of this kind.
     *
     * @return the title, identical for every occurrence of this problem type, never {@code null}
     */
    public String title() {
        return title;
    }

    /**
     * Builds a problem detail of this type without extension members.
     *
     * @param status HTTP status code of the response, written to the {@code status} member
     * @param detail human-readable explanation specific to this occurrence; {@code null} omits the
     *     member
     * @param instance URI reference identifying this occurrence (usually the request path); {@code
     *     null} omits the member
     * @return a problem detail carrying this type's {@code type} and {@code title} plus the given
     *     members
     */
    public ProblemDetail toProblemDetail(int status, String detail, String instance) {
        return toProblemDetail(status, detail, instance, Map.of());
    }

    /**
     * Builds a problem detail of this type with extension members.
     *
     * @param status HTTP status code of the response, written to the {@code status} member
     * @param detail human-readable explanation specific to this occurrence; {@code null} omits the
     *     member
     * @param instance URI reference identifying this occurrence (usually the request path); {@code
     *     null} omits the member
     * @param extensions additional members serialized flattened into the top-level JSON object;
     *     {@code null} means none
     * @return a problem detail carrying this type's {@code type} and {@code title} plus the given
     *     members
     */
    public ProblemDetail toProblemDetail(
            int status, String detail, String instance, Map<String, Object> extensions) {
        return new ProblemDetail(type, title, status, detail, instance, extensions);
    }
}
