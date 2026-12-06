package de.idigath.exception;

import de.idigath.model.ProblemDetail;
import de.idigath.model.ProblemType;
import jakarta.persistence.PersistenceException;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.UriInfo;
import jakarta.ws.rs.ext.ExceptionMapper;
import jakarta.ws.rs.ext.Provider;
import java.util.Map;
import org.hibernate.exception.ConstraintViolationException;

/**
 * Maps {@link PersistenceException}s from the database layer to RFC 9457 problem detail responses
 * ({@code application/problem+json}).
 *
 * <p>A Hibernate {@link ConstraintViolationException} with SQLState {@code 23505} (unique
 * constraint violation, e.g. {@code uq_articles_title_ci} or {@code uq_articles_slug}) is mapped to
 * HTTP 409 with the conflicting constraint name in the {@code constraint} extension member. Any
 * other persistence failure keeps the previous behavior: a plain HTTP 500 without a problem body.
 *
 * <p>More specific mappers take precedence: {@code QueryTimeoutException} (a subclass of {@link
 * PersistenceException}) is handled by {@link QueryTimeoutExceptionMapper} as HTTP 504.
 *
 * @see PersistenceException
 * @see ConstraintViolationException
 * @see ProblemDetail
 * @see jakarta.ws.rs.core.Response.Status#CONFLICT
 */
@Provider
public class PersistenceExceptionMapper implements ExceptionMapper<PersistenceException> {

    /** PostgreSQL SQLState for unique constraint violations. */
    private static final String SQLSTATE_UNIQUE_VIOLATION = "23505";

    @Context UriInfo uriInfo;

    @Override
    public Response toResponse(PersistenceException exception) {
        ConstraintViolationException violation = findUniqueViolation(exception);
        if (violation == null) {
            return Response.serverError().build();
        }
        ProblemDetail problem =
                ProblemType.CONFLICT.toProblemDetail(
                        Response.Status.CONFLICT.getStatusCode(),
                        "A unique constraint was violated: "
                                + violation.getConstraintName()
                                + ". Another resource with the same value already exists.",
                        instance(),
                        Map.of("constraint", violation.getConstraintName()));
        return Response.status(Response.Status.CONFLICT) // 409
                .type(ProblemDetail.MEDIA_TYPE)
                .entity(problem)
                .build();
    }

    private String instance() {
        return uriInfo != null ? uriInfo.getRequestUri().getPath() : null;
    }

    private static ConstraintViolationException findUniqueViolation(Throwable throwable) {
        for (Throwable cause = throwable; cause != null; cause = cause.getCause()) {
            if (cause instanceof ConstraintViolationException violation
                    && SQLSTATE_UNIQUE_VIOLATION.equals(violation.getSQLState())) {
                return violation;
            }
        }
        return null;
    }
}
