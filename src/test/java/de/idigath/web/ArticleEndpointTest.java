package de.idigath.web;

import static de.idigath.testsupport.ArticleFixtures.TEST_CONTENT;
import static de.idigath.testsupport.ArticleFixtures.TEST_LOGO_URL;
import static de.idigath.testsupport.ArticleFixtures.TEST_SUMMARY;
import static io.restassured.RestAssured.given;
import static io.restassured.RestAssured.when;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.notNullValue;

import de.idigath.entity.Article;
import de.idigath.entity.Tag;
import de.idigath.testsupport.ArticleFixtures;
import io.quarkus.narayana.jta.QuarkusTransaction;
import io.quarkus.test.common.http.TestHTTPEndpoint;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

/**
 * Integration tests for the {@link ArticleEndpoint} class. Verifies HTTP status codes and response
 * content for article search scenarios.
 *
 * <p>The test container is shared across the test run; each test creates and removes the articles
 * and tags it needs.
 */
@QuarkusTest
@TestHTTPEndpoint(ArticleEndpoint.class)
public class ArticleEndpointTest {

    private final List<String> createdSlugs = new ArrayList<>();
    private final List<String> createdTags = new ArrayList<>();

    @AfterEach
    void cleanupCreatedData() {
        deleteArticles(createdSlugs.toArray(String[]::new));
        deleteTags(createdTags.toArray(String[]::new));
        createdSlugs.clear();
        createdTags.clear();
    }

    @Test
    void getArticle_existingSlug_returns200() {
        String title = "Get article " + UUID.randomUUID();
        String slug = persistTestArticle(title);

        when().get("/{slug}", slug).then().statusCode(200).body("slug", equalTo(slug));
    }

    @Test
    void getArticle_nonExistentSlug_returns404ProblemDetail() {
        when().get("/{slug}", "some-nonexistent-article-slug")
                .then()
                .statusCode(404)
                .header("Content-Type", containsString("application/problem+json"))
                .body("type", equalTo("https://idigath.de/problems/not-found"))
                .body("title", equalTo("Resource Not Found"))
                .body("status", equalTo(404))
                .body("instance", equalTo("/api/articles/some-nonexistent-article-slug"));
    }

    @Test
    void deleteArticle_existingSlug_returns204AndRemovesArticle() {
        String title = uniqueTitle("Endpoint delete test article");
        String slug = persistTestArticle(title);

        when().delete("/{slug}", slug).then().statusCode(204);
        when().get("/{slug}", slug).then().statusCode(404);
    }

    @Test
    void deleteArticle_nonExistentSlug_returns404ProblemDetail() {
        when().delete("/{slug}", "some-nonexistent-article-slug")
                .then()
                .statusCode(404)
                .header("Content-Type", containsString("application/problem+json"))
                .body("type", equalTo("https://idigath.de/problems/not-found"))
                .body("title", equalTo("Resource Not Found"))
                .body("status", equalTo(404));
    }

    @Test
    void searchArticle_noParameters_returnsAllArticles() {
        // Delta assertion: independent of any articles committed by earlier tests.
        int before = given().get("/search").then().statusCode(200).extract().path("totalArticles");
        persistTestArticle(uniqueTitle("No parameters article A"));
        persistTestArticle(uniqueTitle("No parameters article B"));

        when().get("/search")
                .then()
                .statusCode(200)
                .body("totalArticles", equalTo(before + 2))
                .body("currentPage", equalTo(1));
    }

    @Test
    void searchArticle_withPageParameter_returnsFirstPage() {
        String tag = "page-tag-" + UUID.randomUUID();
        persistTestArticle("Page article A " + tag, tag);
        persistTestArticle("Page article B " + tag, tag);
        persistTestArticle("Page article C " + tag, tag);

        when().get("/search?page=1&tag=" + tag)
                .then()
                .statusCode(200)
                .body("totalArticles", equalTo(3))
                .body("articleList.size()", equalTo(3))
                .body("currentPage", equalTo(1));
    }

    @Test
    void searchArticle_pageTwo_returnsEmptyListButTotalAll() {
        String tag = "page-two-tag-" + UUID.randomUUID();
        persistTestArticle("Page two article A " + tag, tag);
        persistTestArticle("Page two article B " + tag, tag);
        persistTestArticle("Page two article C " + tag, tag);

        when().get("/search?page=2&tag=" + tag)
                .then()
                .statusCode(200)
                .body("totalArticles", equalTo(3))
                .body("articleList.size()", equalTo(0))
                .body("currentPage", equalTo(2));
    }

    @Test
    void searchArticle_singleTag_returnsOnlyTaggedArticles() {
        String tag = "single-tag-" + UUID.randomUUID();
        String slugA = persistTestArticle("Single tag article A " + tag, tag);
        String slugB = persistTestArticle("Single tag article B " + tag, tag);
        persistTestArticle("Single tag article C " + tag, "other-" + tag);

        when().get("/search?tag=" + tag)
                .then()
                .statusCode(200)
                .body("totalArticles", equalTo(2))
                .body("articleList.size()", equalTo(2))
                .body("articleList.slug", containsInAnyOrder(slugA, slugB));
    }

    @Test
    void searchArticle_twoTags_returnsOnlyArticleWithBothTags() {
        String tagA = "two-tag-a-" + UUID.randomUUID();
        String tagB = "two-tag-b-" + UUID.randomUUID();
        String slugBoth = persistTestArticle("Two tags article both " + tagA, tagA, tagB);
        persistTestArticle("Two tags article A " + tagA, tagA);
        persistTestArticle("Two tags article B " + tagB, tagB);

        when().get("/search?page=1&tag=" + tagA + "&tag=" + tagB)
                .then()
                .statusCode(200)
                .body("totalArticles", equalTo(1))
                .body("articleList.size()", equalTo(1))
                .body("articleList[0].slug", equalTo(slugBoth));
    }

    @Test
    void searchArticle_textWithEncodedPercentSign_returnsOnlyLiteralMatch() {
        String marker = UUID.randomUUID().toString();
        String title = "Encoded percent " + marker + "%";
        String controlTitle = "Encoded percent control " + marker + "x";
        String slug = persistTestArticle(title);
        persistTestArticle(controlTitle);

        given().queryParam("text", marker + "%")
                .when()
                .get("/search")
                .then()
                .statusCode(200)
                .body("totalArticles", equalTo(1))
                .body("articleList.size()", equalTo(1))
                .body("articleList[0].slug", equalTo(slug));
    }

    @Test
    void addNewArticle_validBody_returns201WithLocationHeader() {
        String title = uniqueTitle("Endpoint post test article");
        String slug = slugOf(title);
        // Register before the call so cleanup also covers a failure after creation.
        createdSlugs.add(slug);

        given().contentType(ContentType.JSON)
                .body(articleJson(title, "Post summary"))
                .when()
                .post()
                .then()
                .statusCode(201)
                .header("Location", containsString(slug))
                .body("title", equalTo(title))
                .body("slug", equalTo(slug));
    }

    @Test
    void addNewArticle_missingTitle_returns400ProblemDetail() {
        String bodyWithoutTitle =
                """
                {
                  "logoUrl": "https://api.idigath.com/logos/test.png",
                  "summary": "Summary",
                  "textContent": "Test content",
                  "sources": [],
                  "tags": []
                }
                """;
        given().contentType(ContentType.JSON)
                .body(bodyWithoutTitle)
                .when()
                .post()
                .then()
                .statusCode(400)
                .header("Content-Type", containsString("application/problem+json"))
                .body("type", equalTo("https://idigath.de/problems/validation-failed"))
                .body("title", equalTo("Validation Failed"))
                .body("status", equalTo(400))
                .body("instance", equalTo("/api/articles"))
                .body("errors", hasItem(containsString("title")));
    }

    @Test
    void addNewArticle_malformedJson_returns400ProblemDetail() {
        given().contentType(ContentType.JSON)
                .body("{ this is not valid json")
                .when()
                .post()
                .then()
                .statusCode(400)
                .header("Content-Type", containsString("application/problem+json"))
                .body("type", equalTo("https://idigath.de/problems/malformed-request"))
                .body("title", equalTo("Malformed Request Body"))
                .body("status", equalTo(400));
    }

    @Test
    void openApiSpec_post400And504_documentProblemDetailSchema() {
        // TestHTTPEndpoint pins RestAssured's base path to /api/articles; the OpenAPI endpoint
        // lives at the server root, so the base path is reset for this request.
        given().basePath("")
                .when()
                .get("/q/openapi?format=JSON")
                .then()
                .statusCode(200)
                .body(
                        "paths.'/api/articles'.post.responses.'400'.content.'application/problem+json'.schema.'$ref'",
                        containsString("ProblemDetail"))
                .body(
                        "paths.'/api/articles'.post.responses.'504'.content.'application/problem+json'.schema.'$ref'",
                        containsString("ProblemDetail"));
    }

    @Test
    void editArticle_existingSlug_returns200AndUpdatesArticle() {
        String title = uniqueTitle("Endpoint edit test article");
        String slug = persistTestArticle(title);

        given().contentType(ContentType.JSON)
                .body(articleJson(title, "Updated summary"))
                .when()
                .put("/{slug}", slug)
                .then()
                .statusCode(200)
                .body("summary", equalTo("Updated summary"))
                .body("slug", equalTo(slug))
                .header("Last-Modified", notNullValue());

        when().get("/{slug}", slug)
                .then()
                .statusCode(200)
                .body("summary", equalTo("Updated summary"));
    }

    @Test
    void editArticle_nonExistentSlug_returns404() {
        String title = "some-nonexistent-article-title";

        given().contentType(ContentType.JSON)
                .body(articleJson(title, "Summary"))
                .when()
                .put("/{slug}", "some-nonexistent-article-slug")
                .then()
                .statusCode(404)
                .header("Content-Type", containsString("application/problem+json"))
                .body("type", equalTo("https://idigath.de/problems/not-found"))
                .body("status", equalTo(404));
    }

    @Test
    void editArticle_titleTakenByAnotherArticle_returns409ProblemDetail() {
        String titleA = uniqueTitle("Endpoint conflict test article A");
        String titleB = uniqueTitle("Endpoint conflict test article B");
        String slugA = persistTestArticle(titleA);
        persistTestArticle(titleB);

        given().contentType(ContentType.JSON)
                .body(articleJson(titleB, "Updated summary"))
                .when()
                .put("/{slug}", slugA)
                .then()
                .statusCode(409)
                .header("Content-Type", containsString("application/problem+json"))
                .body("type", equalTo("https://idigath.de/problems/conflict"))
                .body("title", equalTo("Resource Conflict"))
                .body("status", equalTo(409))
                .body("constraint", equalTo("uq_articles_title_ci"));

        when().get("/{slug}", slugA).then().statusCode(200).body("title", equalTo(titleA));
    }

    @Test
    void editArticle_timestampsInRequestBody_returnsServerManagedTimestamps() {
        String title = uniqueTitle("Endpoint edit timestamps test article");
        String slug = persistTestArticle(title);

        String createdAtBefore =
                when().get("/{slug}", slug).then().statusCode(200).extract().path("createdAt");

        String foreignTimestamp = "2000-01-01T00:00:00";
        given().contentType(ContentType.JSON)
                .body(articleJson(title, "Updated summary", foreignTimestamp))
                .when()
                .put("/{slug}", slug)
                .then()
                .statusCode(200)
                .body("createdAt", equalTo(createdAtBefore))
                .body("updatedAt", not(equalTo(foreignTimestamp)))
                .header("Last-Modified", notNullValue());

        when().get("/{slug}", slug)
                .then()
                .statusCode(200)
                .body("createdAt", equalTo(createdAtBefore));
    }

    @Test
    void editArticle_missingTitle_returns400AndLeavesArticleUnchanged() {
        String title = uniqueTitle("Endpoint validation title test article");
        String slug = persistTestArticle(title);

        String bodyWithoutTitle =
                """
                {
                  "logoUrl": "https://api.idigath.com/logos/test.png",
                  "summary": "Summary",
                  "textContent": "Test content",
                  "sources": [],
                  "tags": []
                }
                """;
        given().contentType(ContentType.JSON)
                .body(bodyWithoutTitle)
                .when()
                .put("/{slug}", slug)
                .then()
                .statusCode(400)
                .body("errors", hasItem(containsString("title")));

        when().get("/{slug}", slug)
                .then()
                .statusCode(200)
                .body("title", equalTo(title))
                .body("summary", equalTo(TEST_SUMMARY));
    }

    @Test
    void editArticle_tooLongSummary_returns400AndLeavesArticleUnchanged() {
        String title = uniqueTitle("Endpoint validation summary test article");
        String slug = persistTestArticle(title);

        given().contentType(ContentType.JSON)
                .body(articleJson(title, "x".repeat(501)))
                .when()
                .put("/{slug}", slug)
                .then()
                .statusCode(400)
                .body("errors", hasItem(containsString("summary")));

        when().get("/{slug}", slug).then().statusCode(200).body("summary", equalTo(TEST_SUMMARY));
    }

    @Test
    void editArticle_nullSources_returns400() {
        String title = uniqueTitle("Endpoint validation sources test article");
        String slug = persistTestArticle(title);

        String bodyWithoutSources =
                """
                {
                  "title": "%s",
                  "logoUrl": "https://api.idigath.com/logos/test.png",
                  "summary": "Summary",
                  "textContent": "Test content",
                  "tags": []
                }
                """
                        .formatted(title);
        given().contentType(ContentType.JSON)
                .body(bodyWithoutSources)
                .when()
                .put("/{slug}", slug)
                .then()
                .statusCode(400)
                .body("errors", hasItem(containsString("sources")));
    }

    @Test
    void getArticle_tableLockedByOtherTransaction_returns504() {
        // statement_timeout=1s applies to every pooled connection via
        // quarkus.datasource.jdbc.additional-jdbc-properties in
        // src/test/resources/application.properties,
        // so the request blocked on the lock times out as QueryTimeoutException -> 504.
        String title = "Locked article " + UUID.randomUUID();
        String slug = persistTestArticle(title);

        QuarkusTransaction.requiringNew()
                .run(() -> {
                    Article.getEntityManager()
                            .createNativeQuery("LOCK TABLE articles IN ACCESS EXCLUSIVE MODE")
                            .executeUpdate();

                    when().get("/{slug}", slug).then().statusCode(504);
                });
    }

    private String persistTestArticle(String title, String... tagNames) {
        String slug = ArticleFixtures.persistCommitted(title, tagNames);
        createdSlugs.add(slug);
        createdTags.addAll(List.of(tagNames));
        return slug;
    }

    private void deleteArticles(String... slugs) {
        QuarkusTransaction.requiringNew()
                .run(() -> {
                    for (String slug : slugs) {
                        Article.delete("slug = ?1", slug);
                    }
                });
    }

    private void deleteTags(String... tagNames) {
        QuarkusTransaction.requiringNew()
                .run(() -> {
                    for (String tagName : tagNames) {
                        Tag.delete("lower(name) = lower(?1)", tagName);
                    }
                });
    }

    private String uniqueTitle(String base) {
        return base + " " + UUID.randomUUID();
    }

    private static String slugOf(String title) {
        return ArticleFixtures.slugify(title);
    }

    private String articleJson(String title, String summary) {
        return """
        {
          "title": "%s",
          "logoUrl": "%s",
          "summary": "%s",
          "textContent": "%s",
          "sources": [],
          "tags": []
        }
        """
                .formatted(title, TEST_LOGO_URL, summary, TEST_CONTENT);
    }

    private String articleJson(String title, String summary, String timestamp) {
        return """
        {
          "title": "%s",
          "logoUrl": "%s",
          "summary": "%s",
          "textContent": "%s",
          "createdAt": "%s",
          "updatedAt": "%s",
          "sources": [],
          "tags": []
        }
        """
                .formatted(title, TEST_LOGO_URL, summary, TEST_CONTENT, timestamp, timestamp);
    }
}
