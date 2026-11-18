package de.idigath.exception;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import de.idigath.model.ProblemDetail;
import de.idigath.model.ProblemType;
import jakarta.persistence.QueryTimeoutException;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.UriInfo;
import java.net.URI;
import java.sql.SQLException;
import org.hibernate.exception.JDBCConnectionException;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@link QueryTimeoutExceptionMapper}. Pins the contract boundary: only query
 * timeouts map to 504 (as an RFC 9457 problem detail body), while connection failures (e.g. a hung
 * or dropped database connection) must fall through to the default 500 handling.
 */
class QueryTimeoutExceptionMapperTest {

    private final QueryTimeoutExceptionMapper mapper = new QueryTimeoutExceptionMapper();

    @Test
    void toResponse_queryTimeout_returns504ProblemDetail() {
        UriInfo uriInfo = mock(UriInfo.class);
        when(uriInfo.getRequestUri()).thenReturn(URI.create("http://localhost:8080/api/articles"));
        mapper.uriInfo = uriInfo;

        Response response =
                mapper.toResponse(
                        new QueryTimeoutException("canceling statement due to statement timeout"));

        assertThat(response.getStatus()).isEqualTo(504);
        assertThat(response.getMediaType()).isEqualTo(new MediaType("application", "problem+json"));
        ProblemDetail problem = (ProblemDetail) response.getEntity();
        assertThat(problem.type()).isEqualTo(ProblemType.QUERY_TIMEOUT.type());
        assertThat(problem.title()).isEqualTo(ProblemType.QUERY_TIMEOUT.title());
        assertThat(problem.status()).isEqualTo(504);
        assertThat(problem.detail()).isNotBlank();
        assertThat(problem.instance()).isEqualTo("/api/articles");
    }

    @Test
    void mapper_handlesOnlyQueryTimeout_connectionFailureNotMappedTo504() {
        assertThat(QueryTimeoutExceptionMapper.class.getGenericInterfaces()[0].getTypeName())
                .contains("ExceptionMapper<jakarta.persistence.QueryTimeoutException>");
        assertThat(new JDBCConnectionException("connection broken", new SQLException("08006")))
                .isNotInstanceOf(QueryTimeoutException.class);
    }
}
