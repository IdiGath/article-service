package de.idigath.exception;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.fasterxml.jackson.core.JsonLocation;
import com.fasterxml.jackson.core.JsonParseException;
import de.idigath.model.ProblemDetail;
import de.idigath.model.ProblemType;
import jakarta.ws.rs.WebApplicationException;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.UriInfo;
import java.net.URI;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@link WebApplicationExceptionMapper}. Pins the contract: only a 400
 * WebApplicationException caused by a Jackson parse failure becomes an RFC 9457 problem detail;
 * every other WebApplicationException passes through with its original response untouched.
 */
class WebApplicationExceptionMapperTest {

    private final WebApplicationExceptionMapper mapper = new WebApplicationExceptionMapper();

    @Test
    void toResponse_malformedJsonWrappedAs400_returns400ProblemDetail() {
        UriInfo uriInfo = mock(UriInfo.class);
        when(uriInfo.getRequestUri()).thenReturn(URI.create("http://localhost:8080/api/articles"));
        mapper.uriInfo = uriInfo;
        var parseFailure = new JsonParseException("Unexpected character", JsonLocation.NA);
        var exception = new WebApplicationException(parseFailure, Response.Status.BAD_REQUEST);

        Response response = mapper.toResponse(exception);

        assertThat(response.getStatus()).isEqualTo(400);
        assertThat(response.getMediaType()).isEqualTo(new MediaType("application", "problem+json"));
        ProblemDetail problem = (ProblemDetail) response.getEntity();
        assertThat(problem.type()).isEqualTo(ProblemType.MALFORMED_REQUEST.type());
        assertThat(problem.title()).isEqualTo(ProblemType.MALFORMED_REQUEST.title());
        assertThat(problem.status()).isEqualTo(400);
        assertThat(problem.instance()).isEqualTo("/api/articles");
    }

    @Test
    void toResponse_nonJacksonWebApplicationException_passesOriginalResponseThrough() {
        Response original = Response.status(Response.Status.CONFLICT).entity("keep me").build();
        var exception = new WebApplicationException(original);

        Response response = mapper.toResponse(exception);

        assertThat(response).isSameAs(original);
    }
}
