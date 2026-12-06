package de.idigath.web;

import de.idigath.model.ArticleDto;
import de.idigath.model.ArticleOverview;
import de.idigath.model.ProblemDetail;
import de.idigath.service.ArticleService;
import jakarta.inject.Inject;
import jakarta.validation.Valid;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.DELETE;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.NotFoundException;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.PUT;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.UriInfo;
import java.net.URI;
import java.time.ZoneId;
import java.util.Date;
import java.util.List;
import org.eclipse.microprofile.openapi.annotations.Operation;
import org.eclipse.microprofile.openapi.annotations.media.Content;
import org.eclipse.microprofile.openapi.annotations.media.Schema;
import org.eclipse.microprofile.openapi.annotations.parameters.Parameter;
import org.eclipse.microprofile.openapi.annotations.responses.APIResponse;
import org.eclipse.microprofile.openapi.annotations.responses.APIResponses;
import org.eclipse.microprofile.openapi.annotations.tags.Tag;
import org.jboss.resteasy.reactive.RestResponse;

@Path("/api/articles")
@Tag(name = "Articles", description = "Article operations: read, search, create, update, delete.")
public class ArticleEndpoint {

    @Inject ArticleService articleService;

    @GET
    @Path("/{slug}")
    @Produces(MediaType.APPLICATION_JSON)
    @Operation(
            operationId = "getArticle",
            summary = "Get an article by slug",
            description =
                    "Exact slug match. The slug is the URL-friendly identifier generated from the"
                            + " title on creation.")
    @APIResponses({
        @APIResponse(
                responseCode = "200",
                description = "Article found",
                content = @Content(schema = @Schema(implementation = ArticleDto.class))),
        @APIResponse(
                responseCode = "404",
                description = "No article with the given slug",
                content =
                        @Content(
                                mediaType = ProblemDetail.MEDIA_TYPE,
                                schema = @Schema(implementation = ProblemDetail.class))),
        @APIResponse(
                responseCode = "504",
                description =
                        "Database query timeout; the body is an RFC 9457 problem detail"
                                + " (application/problem+json)",
                content =
                        @Content(
                                mediaType = ProblemDetail.MEDIA_TYPE,
                                schema = @Schema(implementation = ProblemDetail.class)))
    })
    public RestResponse<ArticleDto> getArticle(
            @Parameter(description = "Exact article slug (URL-friendly unique identifier)")
                    @PathParam("slug")
                    String slug) {
        var result = articleService.findArticleBySlug(slug);
        return RestResponse.ok(result);
    }

    @GET
    @Path("/search")
    @Produces(MediaType.APPLICATION_JSON)
    @Operation(
            operationId = "searchArticle",
            summary = "Search articles by text and/or tags",
            description =
                    "Text query is a case-insensitive substring match on the title; LIKE wildcards"
                            + " % and _ are treated literally. An article matches only if it has ALL"
                            + " given tags (case-insensitive). Null/blank tags are ignored. Page is"
                            + " 1-based, page size is 10; null or non-positive page returns the first"
                            + " page. Returns an empty list when nothing matches.")
    @APIResponses({
        @APIResponse(
                responseCode = "200",
                description = "Matching articles (possibly an empty list)",
                content = @Content(schema = @Schema(implementation = ArticleOverview.class))),
        @APIResponse(
                responseCode = "504",
                description =
                        "Database query timeout; the body is an RFC 9457 problem detail"
                                + " (application/problem+json)",
                content =
                        @Content(
                                mediaType = ProblemDetail.MEDIA_TYPE,
                                schema = @Schema(implementation = ProblemDetail.class)))
    })
    public RestResponse<ArticleOverview> searchArticle(
            @Parameter(
                            description =
                                    "1-based page number; null or non-positive returns the first"
                                            + " page")
                    @QueryParam("page")
                    Integer page,
            @Parameter(
                            description =
                                    "Case-insensitive substring to match in the title; LIKE"
                                            + " wildcards are literal")
                    @QueryParam("text")
                    String text,
            @Parameter(
                            description =
                                    "Tags the article must have all of (AND logic); null/blank"
                                            + " entries ignored")
                    @QueryParam("tag")
                    List<String> tags) {
        var result = articleService.searchArticleOverview(page, text, tags);
        return RestResponse.ok(result);
    }

    @POST
    @Consumes(MediaType.APPLICATION_JSON)
    @Produces(MediaType.APPLICATION_JSON)
    @Operation(
            operationId = "addNewArticle",
            summary = "Create an article",
            description =
                    "Persists a new article. Responds 201 with the created article in the body and"
                            + " a Location header pointing to it. Tags are matched case-insensitively"
                            + " by name and reused across articles.")
    @APIResponses({
        @APIResponse(
                responseCode = "201",
                description = "Article created; Location header points to it",
                content = @Content(schema = @Schema(implementation = ArticleDto.class))),
        @APIResponse(
                responseCode = "400",
                description =
                        "Malformed request body or failed validation; the body is an RFC 9457"
                                + " problem detail (application/problem+json) listing the invalid"
                                + " fields in its 'errors' extension member",
                content =
                        @Content(
                                mediaType = ProblemDetail.MEDIA_TYPE,
                                schema = @Schema(implementation = ProblemDetail.class))),
        @APIResponse(
                responseCode = "409",
                description =
                        "Unique constraint violated (e.g. title or slug already taken by another"
                                + " article); the body is an RFC 9457 problem detail"
                                + " (application/problem+json) naming the constraint in its"
                                + " 'constraint' extension member",
                content =
                        @Content(
                                mediaType = ProblemDetail.MEDIA_TYPE,
                                schema = @Schema(implementation = ProblemDetail.class))),
        @APIResponse(
                responseCode = "504",
                description =
                        "Database query timeout; the body is an RFC 9457 problem detail"
                                + " (application/problem+json)",
                content =
                        @Content(
                                mediaType = ProblemDetail.MEDIA_TYPE,
                                schema = @Schema(implementation = ProblemDetail.class)))
    })
    public RestResponse<ArticleDto> addNewArticle(
            @Parameter(description = "New article payload") @Valid ArticleDto newArticle,
            @Context UriInfo uriinfo) {
        // TODO: AI integration — classify article (auto-tags/categories)
        // and spell-check without altering writing style before saving
        var result = articleService.addNewArticle(newArticle);
        URI location = uriinfo.getAbsolutePathBuilder().path(result.slug()).build();
        return RestResponse.ResponseBuilder.<ArticleDto>created(location).entity(result).build();
    }

    @DELETE
    @Path("/{slug}")
    @Operation(
            operationId = "deleteArticle",
            summary = "Delete an article by slug",
            description = "Exact slug match.")
    @APIResponses({
        @APIResponse(responseCode = "204", description = "Article deleted"),
        @APIResponse(
                responseCode = "404",
                description =
                        "No article with the given slug; the body is an RFC 9457 problem detail"
                                + " (application/problem+json)",
                content =
                        @Content(
                                mediaType = ProblemDetail.MEDIA_TYPE,
                                schema = @Schema(implementation = ProblemDetail.class))),
        @APIResponse(
                responseCode = "504",
                description =
                        "Database query timeout; the body is an RFC 9457 problem detail"
                                + " (application/problem+json)",
                content =
                        @Content(
                                mediaType = ProblemDetail.MEDIA_TYPE,
                                schema = @Schema(implementation = ProblemDetail.class)))
    })
    public RestResponse<Void> deleteArticle(
            @Parameter(description = "Exact article slug (URL-friendly unique identifier)")
                    @PathParam("slug")
                    String slug) {
        var rows = articleService.deleteArticleBySlug(slug);
        if (rows == 0) {
            throw new NotFoundException("Article with slug: " + slug + " not found");
        }
        return RestResponse.noContent();
    }

    @PUT
    @Path("/{slug}")
    @Consumes(MediaType.APPLICATION_JSON)
    @Produces(MediaType.APPLICATION_JSON)
    @Operation(
            operationId = "editArticle",
            summary = "Update an article",
            description =
                    "Updates an article with an exact slug match. The slug never changes (a renamed"
                            + " title keeps the URL stable). Responds with 200 and last-Modified"
                            + " header.")
    @APIResponses({
        @APIResponse(
                responseCode = "200",
                description = "Updated article with Last-Modified header",
                content = @Content(schema = @Schema(implementation = ArticleDto.class))),
        @APIResponse(
                responseCode = "400",
                description =
                        "Request body failed validation; the body is an RFC 9457 problem detail"
                                + " (application/problem+json) listing the invalid fields in its"
                                + " 'errors' extension member",
                content =
                        @Content(
                                mediaType = ProblemDetail.MEDIA_TYPE,
                                schema = @Schema(implementation = ProblemDetail.class))),
        @APIResponse(
                responseCode = "404",
                description =
                        "No article with this slug; the body is an RFC 9457 problem detail"
                                + " (application/problem+json)",
                content =
                        @Content(
                                mediaType = ProblemDetail.MEDIA_TYPE,
                                schema = @Schema(implementation = ProblemDetail.class))),
        @APIResponse(
                responseCode = "409",
                description =
                        "Unique constraint violated (e.g. the new title is already taken by another"
                                + " article); the body is an RFC 9457 problem detail"
                                + " (application/problem+json) naming the constraint in its"
                                + " 'constraint' extension member",
                content =
                        @Content(
                                mediaType = ProblemDetail.MEDIA_TYPE,
                                schema = @Schema(implementation = ProblemDetail.class))),
        @APIResponse(
                responseCode = "504",
                description =
                        "Database query timeout; the body is an RFC 9457 problem detail"
                                + " (application/problem+json)",
                content =
                        @Content(
                                mediaType = ProblemDetail.MEDIA_TYPE,
                                schema = @Schema(implementation = ProblemDetail.class)))
    })
    public RestResponse<ArticleDto> editArticle(
            @Parameter(description = "Exact article slug (URL-friendly unique identifier)")
                    @PathParam("slug")
                    String slug,
            @Parameter(description = "New version of the article") @Valid ArticleDto article) {
        var result = articleService.editArticle(article, slug);
        Date updatedAt = Date.from(result.updatedAt().atZone(ZoneId.systemDefault()).toInstant());
        return RestResponse.ResponseBuilder.ok(result).lastModified(updatedAt).build();
    }
}
