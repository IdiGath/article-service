package de.idigath.model;

import com.fasterxml.jackson.annotation.JsonAnyGetter;
import com.fasterxml.jackson.annotation.JsonInclude;
import java.util.Map;

/**
 * RFC 9457 problem detail: the body of an {@code application/problem+json} error response.
 *
 * <p>Carries the five standard members — {@code type} (URI reference identifying the problem type;
 * when absent it defaults to {@code about:blank}), {@code title} (short human-readable summary of
 * the problem type, identical across occurrences of the same type), {@code status} (HTTP status
 * code of the response), {@code detail} (human-readable explanation specific to this occurrence)
 * and {@code instance} (URI reference identifying this specific occurrence, usually the request
 * path). Every member is optional: members that are {@code null} are omitted from the JSON.
 *
 * <p>Additional extension members (RFC 9457, Section 3.2 — e.g. the {@code errors} array of a
 * validation problem) are carried in {@code extensions} and serialized flattened into the top-level
 * JSON object, never as a nested {@code "extensions"} property.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ProblemDetail(
        String type,
        String title,
        Integer status,
        String detail,
        String instance,
        Map<String, Object> extensions) {

    /** Media type of an RFC 9457 problem detail response body (RFC 9457, Section 3). */
    public static final String MEDIA_TYPE = "application/problem+json";

    /**
     * Normalizes a {@code null} {@code extensions} map to an empty map, so the any-getter accessor
     * never returns {@code null}.
     */
    public ProblemDetail {
        extensions = extensions == null ? Map.of() : extensions;
    }

    /**
     * Extension members of this problem detail, serialized flattened into the top-level JSON object
     * (RFC 9457, Section 3.2).
     *
     * @return the extension members as entries of a JSON object; empty when the problem has none,
     *     never {@code null}
     */
    @JsonAnyGetter
    public Map<String, Object> extensions() {
        return extensions;
    }
}
