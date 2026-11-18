package de.idigath.exception;

import de.idigath.model.ProblemDetail;
import de.idigath.model.ProblemType;
import jakarta.persistence.QueryTimeoutException;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.UriInfo;
import jakarta.ws.rs.ext.ExceptionMapper;
import jakarta.ws.rs.ext.Provider;

/**
 * Maps {@link QueryTimeoutException} to an HTTP 504 Gateway Timeout response with an RFC 9457
 * problem detail body ({@code application/problem+json}).
 *
 * <p>This exception mapper handles database query timeout exceptions that occur when a database
 * operation exceeds the configured statement timeout (PostgreSQL {@code statement_timeout}).
 *
 * <p>The mapper converts the technical database exception into a proper HTTP response with status
 * code 504 (Gateway Timeout) and a problem detail body, indicating that the upstream server (the
 * database) failed to respond in a timely manner. The problem's {@code instance} member is the
 * request path.
 *
 * <p>This ensures that API clients receive a meaningful HTTP status code and a machine-readable
 * problem body instead of an internal server error (500) or a raw JDBC exception.
 *
 * @see QueryTimeoutException
 * @see ProblemDetail
 * @see jakarta.ws.rs.core.Response.Status#GATEWAY_TIMEOUT
 */
@Provider
public class QueryTimeoutExceptionMapper implements ExceptionMapper<QueryTimeoutException> {

    @Context UriInfo uriInfo;

    @Override
    public Response toResponse(QueryTimeoutException exception) {
        ProblemDetail problem =
                ProblemType.QUERY_TIMEOUT.toProblemDetail(
                        Response.Status.GATEWAY_TIMEOUT.getStatusCode(),
                        "The database did not respond within the configured statement timeout.",
                        instance());
        return Response.status(Response.Status.GATEWAY_TIMEOUT) // 504
                .type(ProblemDetail.MEDIA_TYPE)
                .entity(problem)
                .build();
    }

    private String instance() {
        return uriInfo != null ? uriInfo.getRequestUri().getPath() : null;
    }
}
