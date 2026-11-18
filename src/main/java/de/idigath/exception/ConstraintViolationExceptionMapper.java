package de.idigath.exception;

import de.idigath.model.ProblemDetail;
import de.idigath.model.ProblemType;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Path;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.UriInfo;
import jakarta.ws.rs.ext.ExceptionMapper;
import jakarta.ws.rs.ext.Provider;
import java.util.List;
import java.util.Map;

/**
 * Maps {@link ConstraintViolationException} (Bean Validation failures on request bodies, e.g. from
 * {@code @Valid} endpoint parameters) to an HTTP 400 response with an RFC 9457 problem detail body
 * ({@code application/problem+json}).
 *
 * <p>The problem's {@code errors} extension member lists one {@code "field: message"} entry per
 * violated constraint, so clients can pinpoint the invalid fields instead of receiving a 500 from
 * the database layer. The problem's {@code instance} member is the request path.
 *
 * @see ConstraintViolationException
 * @see ProblemDetail
 * @see jakarta.ws.rs.core.Response.Status#BAD_REQUEST
 */
@Provider
public class ConstraintViolationExceptionMapper
        implements ExceptionMapper<ConstraintViolationException> {

    @Context UriInfo uriInfo;

    @Override
    public Response toResponse(ConstraintViolationException exception) {
        List<String> errors =
                exception.getConstraintViolations().stream()
                        .map(violation ->
                                leafField(violation.getPropertyPath())
                                        + ": "
                                        + violation.getMessage())
                        .sorted()
                        .toList();
        ProblemDetail problem =
                ProblemType.VALIDATION_FAILED.toProblemDetail(
                        Response.Status.BAD_REQUEST.getStatusCode(),
                        "The request body failed validation; the 'errors' member lists the invalid fields.",
                        instance(),
                        Map.of("errors", errors));
        return Response.status(Response.Status.BAD_REQUEST) // 400
                .type(ProblemDetail.MEDIA_TYPE)
                .entity(problem)
                .build();
    }

    private String instance() {
        return uriInfo != null ? uriInfo.getRequestUri().getPath() : null;
    }

    private static String leafField(Path path) {
        String leaf = null;
        for (Path.Node node : path) {
            leaf = node.getName();
        }
        return leaf != null ? leaf : "request";
    }
}
