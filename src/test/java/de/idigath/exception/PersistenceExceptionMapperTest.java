package de.idigath.exception;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import de.idigath.model.ProblemDetail;
import de.idigath.model.ProblemType;
import jakarta.persistence.PersistenceException;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.UriInfo;
import java.net.URI;
import java.sql.SQLException;
import org.hibernate.exception.ConstraintViolationException;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@link PersistenceExceptionMapper}. Pins the contract boundary: only unique
 * constraint violations (SQLState 23505) map to 409 as an RFC 9457 problem detail; every other
 * persistence failure keeps the plain 500 handling.
 */
class PersistenceExceptionMapperTest {

    private final PersistenceExceptionMapper mapper = new PersistenceExceptionMapper();

    @Test
    void toResponse_uniqueViolation_returns409ProblemDetail() {
        UriInfo uriInfo = mock(UriInfo.class);
        when(uriInfo.getRequestUri())
                .thenReturn(URI.create("http://localhost:8080/api/articles/x"));
        mapper.uriInfo = uriInfo;

        SQLException root =
                new SQLException("duplicate key value violates unique constraint", "23505");
        ConstraintViolationException hibernateViolation =
                new ConstraintViolationException(
                        "could not execute statement", root, "uq_articles_title_ci");
        PersistenceException exception = new PersistenceException("wrap", hibernateViolation);

        Response response = mapper.toResponse(exception);

        assertThat(response.getStatus()).isEqualTo(409);
        assertThat(response.getMediaType()).isEqualTo(new MediaType("application", "problem+json"));
        ProblemDetail problem = (ProblemDetail) response.getEntity();
        assertThat(problem.type()).isEqualTo(ProblemType.CONFLICT.type());
        assertThat(problem.title()).isEqualTo(ProblemType.CONFLICT.title());
        assertThat(problem.status()).isEqualTo(409);
        assertThat(problem.detail()).contains("uq_articles_title_ci");
        assertThat(problem.instance()).isEqualTo("/api/articles/x");
        assertThat(problem.extensions()).containsEntry("constraint", "uq_articles_title_ci");
    }

    @Test
    void toResponse_nonUniquePersistenceFailure_returnsPlain500() {
        Response response = mapper.toResponse(new PersistenceException("connection lost"));

        assertThat(response.getStatus()).isEqualTo(500);
        assertThat(response.getEntity()).isNull();
    }

    @Test
    void toResponse_nonUniqueConstraintViolation_returnsPlain500() {
        SQLException root = new SQLException("value too long", "22001");
        ConstraintViolationException hibernateViolation =
                new ConstraintViolationException("could not execute statement", root, "some_check");

        Response response = mapper.toResponse(new PersistenceException("wrap", hibernateViolation));

        assertThat(response.getStatus()).isEqualTo(500);
        assertThat(response.getEntity()).isNull();
    }
}
