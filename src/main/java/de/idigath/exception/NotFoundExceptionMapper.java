package de.idigath.exception;

import de.idigath.model.ProblemDetail;
import de.idigath.model.ProblemType;
import jakarta.ws.rs.NotFoundException;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.UriInfo;
import jakarta.ws.rs.ext.ExceptionMapper;
import jakarta.ws.rs.ext.Provider;

/**
 * Maps {@link NotFoundException} to an HTTP 404 response with an RFC 9457 problem detail body
 * ({@code application/problem+json}).
 *
 * <p>This mapper takes precedence over {@link WebApplicationExceptionMapper} (more specific
 * exception type) and over the built-in RESTEasy Reactive mapper, which returns an empty body. The
 * problem's {@code instance} member is the request path.
 *
 * @see NotFoundException
 * @see ProblemDetail
 * @see jakarta.ws.rs.core.Response.Status#NOT_FOUND
 */
@Provider
public class NotFoundExceptionMapper implements ExceptionMapper<NotFoundException> {

    @Context UriInfo uriInfo;

    @Override
    public Response toResponse(NotFoundException exception) {
        ProblemDetail problem =
                ProblemType.NOT_FOUND.toProblemDetail(
                        Response.Status.NOT_FOUND.getStatusCode(),
                        exception.getMessage(),
                        instance());
        return Response.status(Response.Status.NOT_FOUND) // 404
                .type(ProblemDetail.MEDIA_TYPE)
                .entity(problem)
                .build();
    }

    private String instance() {
        return uriInfo != null ? uriInfo.getRequestUri().getPath() : null;
    }
}
