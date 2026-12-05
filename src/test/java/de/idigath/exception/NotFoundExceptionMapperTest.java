package de.idigath.exception;

import static org.assertj.core.api.Assertions.assertThat;

import de.idigath.model.ProblemDetail;
import de.idigath.model.ProblemType;
import jakarta.ws.rs.NotFoundException;
import jakarta.ws.rs.core.Response;
import org.junit.jupiter.api.Test;

class NotFoundExceptionMapperTest {

    private final NotFoundExceptionMapper mapper = new NotFoundExceptionMapper();

    @Test
    void toResponse_notFound_returns404ProblemDetail() {
        var response = mapper.toResponse(new NotFoundException("Article with slug: x not found"));

        assertThat(response.getStatus()).isEqualTo(Response.Status.NOT_FOUND.getStatusCode());
        assertThat(response.getMediaType().toString()).isEqualTo(ProblemDetail.MEDIA_TYPE);
        var problem = (ProblemDetail) response.getEntity();
        assertThat(problem.type()).isEqualTo(ProblemType.NOT_FOUND.type());
        assertThat(problem.title()).isEqualTo(ProblemType.NOT_FOUND.title());
        assertThat(problem.status()).isEqualTo(404);
        assertThat(problem.detail()).isEqualTo("Article with slug: x not found");
    }
}
