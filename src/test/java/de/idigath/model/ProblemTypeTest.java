package de.idigath.model;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@link ProblemType}. Pins the stable type URIs and titles of the known problem
 * types and the factory mapping onto {@link ProblemDetail}.
 */
class ProblemTypeTest {

    @Test
    void toProblemDetail_withExtensions_buildsProblemCarryingAllGivenMembers() {
        var problem =
                ProblemType.VALIDATION_FAILED.toProblemDetail(
                        400, "detail", "/api/articles", Map.of("errors", List.of("title: blank")));

        assertThat(problem.type()).isEqualTo("https://idigath.de/problems/validation-failed");
        assertThat(problem.title()).isEqualTo("Validation Failed");
        assertThat(problem.status()).isEqualTo(400);
        assertThat(problem.detail()).isEqualTo("detail");
        assertThat(problem.instance()).isEqualTo("/api/articles");
        assertThat(problem.extensions()).isEqualTo(Map.of("errors", List.of("title: blank")));
    }

    @Test
    void toProblemDetail_withoutExtensions_buildsProblemWithEmptyExtensions() {
        var problem = ProblemType.QUERY_TIMEOUT.toProblemDetail(504, "timeout", "/api/articles");

        assertThat(problem.type()).isEqualTo("https://idigath.de/problems/query-timeout");
        assertThat(problem.title()).isEqualTo("Database Query Timeout");
        assertThat(problem.status()).isEqualTo(504);
        assertThat(problem.extensions()).isEmpty();
    }
}
