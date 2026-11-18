package de.idigath.exception;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import de.idigath.model.ProblemDetail;
import de.idigath.model.ProblemType;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Path;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.UriInfo;
import java.net.URI;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@link ConstraintViolationExceptionMapper}. Pins the contract: validation failures
 * map to 400 with an RFC 9457 problem detail body ({@code application/problem+json}) whose {@code
 * errors} extension member lists {@code "field: message"} entries.
 */
class ConstraintViolationExceptionMapperTest {

    private final ConstraintViolationExceptionMapper mapper =
            new ConstraintViolationExceptionMapper();

    @Test
    @SuppressWarnings("unchecked")
    void toResponse_violations_returns400ProblemDetailWithErrorsExtension() {
        ConstraintViolation<?> violation = mock(ConstraintViolation.class);
        Path path = mock(Path.class);
        Path.Node node = mock(Path.Node.class);
        when(node.getName()).thenReturn("title");
        when(path.iterator()).thenReturn(List.of(node).iterator());
        when(violation.getPropertyPath()).thenReturn(path);
        when(violation.getMessage()).thenReturn("must not be blank");
        UriInfo uriInfo = mock(UriInfo.class);
        when(uriInfo.getRequestUri()).thenReturn(URI.create("http://localhost:8080/api/articles"));
        mapper.uriInfo = uriInfo;

        Response response = mapper.toResponse(new ConstraintViolationException(Set.of(violation)));

        assertThat(response.getStatus()).isEqualTo(400);
        assertThat(response.getMediaType()).isEqualTo(new MediaType("application", "problem+json"));
        ProblemDetail problem = (ProblemDetail) response.getEntity();
        assertThat(problem.type()).isEqualTo(ProblemType.VALIDATION_FAILED.type());
        assertThat(problem.title()).isEqualTo(ProblemType.VALIDATION_FAILED.title());
        assertThat(problem.status()).isEqualTo(400);
        assertThat(problem.instance()).isEqualTo("/api/articles");
        assertThat(problem.extensions())
                .isEqualTo(Map.of("errors", List.of("title: must not be blank")));
    }
}
