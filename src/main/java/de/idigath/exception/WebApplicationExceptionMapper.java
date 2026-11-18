package de.idigath.exception;

import com.fasterxml.jackson.core.JsonProcessingException;
import de.idigath.model.ProblemDetail;
import de.idigath.model.ProblemType;
import jakarta.ws.rs.WebApplicationException;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.UriInfo;
import jakarta.ws.rs.ext.ExceptionMapper;
import jakarta.ws.rs.ext.Provider;

/**
 * Maps request-body deserialization failures to an HTTP 400 response with an RFC 9457 problem
 * detail body ({@code application/problem+json}).
 *
 * <p>The JSON message body reader wraps Jackson {@link JsonProcessingException}s (e.g. a
 * syntactically malformed JSON body) into a {@link WebApplicationException} with status 400. This
 * mapper rewrites exactly those to a {@code malformed-request} problem detail whose {@code
 * instance} member is the request path. Every other {@link WebApplicationException} is passed
 * through unchanged via {@link WebApplicationException#getResponse()}, preserving the default
 * handling; more specific built-in mappers (e.g. for {@code NotFoundException}) take precedence
 * over this one.
 *
 * @see WebApplicationException
 * @see ProblemDetail
 * @see jakarta.ws.rs.core.Response.Status#BAD_REQUEST
 */
@Provider
public class WebApplicationExceptionMapper implements ExceptionMapper<WebApplicationException> {

    @Context UriInfo uriInfo;

    @Override
    public Response toResponse(WebApplicationException exception) {
        boolean malformedJsonBody =
                exception.getResponse().getStatus() == Response.Status.BAD_REQUEST.getStatusCode()
                        && exception.getCause() instanceof JsonProcessingException;
        if (!malformedJsonBody) {
            return exception.getResponse();
        }
        ProblemDetail problem =
                ProblemType.MALFORMED_REQUEST.toProblemDetail(
                        Response.Status.BAD_REQUEST.getStatusCode(),
                        "The request body could not be parsed as JSON.",
                        instance());
        return Response.status(Response.Status.BAD_REQUEST) // 400
                .type(ProblemDetail.MEDIA_TYPE)
                .entity(problem)
                .build();
    }

    private String instance() {
        return uriInfo != null ? uriInfo.getRequestUri().getPath() : null;
    }
}
