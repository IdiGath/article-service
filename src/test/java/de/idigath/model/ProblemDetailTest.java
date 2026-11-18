package de.idigath.model;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@link ProblemDetail}. Pins the RFC 9457 wire format: standard members under their
 * names, {@code null} members omitted, extension members flattened into the top-level JSON object
 * instead of a nested {@code "extensions"} property.
 */
class ProblemDetailTest {

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    void serialize_allMembersPresent_writesStandardMembersAndFlattenedExtensions()
            throws Exception {
        var problem =
                new ProblemDetail(
                        "https://idigath.de/problems/validation-failed",
                        "Validation Failed",
                        400,
                        "The request body failed validation.",
                        "/api/articles",
                        Map.of("errors", List.of("title: must not be blank")));

        JsonNode json = objectMapper.readTree(objectMapper.writeValueAsString(problem));

        assertThat(json.get("type").asText())
                .isEqualTo("https://idigath.de/problems/validation-failed");
        assertThat(json.get("title").asText()).isEqualTo("Validation Failed");
        assertThat(json.get("status").asInt()).isEqualTo(400);
        assertThat(json.get("detail").asText()).isEqualTo("The request body failed validation.");
        assertThat(json.get("instance").asText()).isEqualTo("/api/articles");
        assertThat(json.get("errors").get(0).asText()).isEqualTo("title: must not be blank");
        assertThat(json.has("extensions")).isFalse();
    }

    @Test
    void serialize_nullMembers_omittedFromJson() throws Exception {
        var problem = new ProblemDetail(null, "Title", 400, null, null, null);

        JsonNode json = objectMapper.readTree(objectMapper.writeValueAsString(problem));

        assertThat(json.has("type")).isFalse();
        assertThat(json.has("detail")).isFalse();
        assertThat(json.has("instance")).isFalse();
        assertThat(json.has("extensions")).isFalse();
        assertThat(json.get("title").asText()).isEqualTo("Title");
        assertThat(json.get("status").asInt()).isEqualTo(400);
    }

    @Test
    void constructor_nullExtensions_normalizedToEmptyMap() {
        var problem = new ProblemDetail("t", "t", 400, null, null, null);

        assertThat(problem.extensions()).isEmpty();
    }
}
