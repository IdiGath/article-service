package de.idigath.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import de.idigath.entity.Article;
import de.idigath.entity.Source;
import de.idigath.entity.Tag;
import de.idigath.model.ArticleDto;
import de.idigath.model.SourceDto;
import de.idigath.model.TagDto;
import de.idigath.testsupport.ArticleFixtures;
import io.quarkus.test.TestTransaction;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import jakarta.ws.rs.NotFoundException;
import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/**
 * Integration tests for {@link ArticleService}. Each test runs in a rolled-back transaction and
 * creates the articles and tags it needs.
 */
@QuarkusTest
public class ArticleServiceTest {

    private static final String TAG_JAVA = "Java";
    private static final String TAG_PERFORMANCE = "Performance";
    private static final String TAG_NIXOS = "NixOs";

    @Inject ArticleService articleService;

    @Test
    @TestTransaction
    void findArticleBySlug_existingSlug_returnsArticle() {
        String title = "Weekend test article: 100%";
        persistTestArticle(title, Set.of("TestTag"));

        var result = articleService.findArticleBySlug("weekend-test-article-100");

        assertThat(result.title()).isEqualTo(title);
    }

    @Test
    void findArticleBySlug_nonExistentSlug_throwsNotFoundException() {
        assertThatThrownBy(() -> articleService.findArticleBySlug("no-such-article-slug"))
                .isInstanceOf(NotFoundException.class)
                .hasMessageContaining("no-such-article-slug");
    }

    @Test
    @TestTransaction
    void searchArticleOverview_nullPageAndTags_returnsFirstPage() {
        String prefix = "Paging null " + UUID.randomUUID();
        persistThreeArticles(prefix);

        var result = articleService.searchArticleOverview(null, prefix, null);

        assertThat(result.totalArticles()).isEqualTo(3);
        assertThat(result.articleList()).hasSize(3);
        assertThat(result.currentPage()).isEqualTo(1);
    }

    @Test
    @TestTransaction
    void searchArticleOverview_negativePage_returnsFirstPage() {
        String prefix = "Paging negative " + UUID.randomUUID();
        persistThreeArticles(prefix);

        var result = articleService.searchArticleOverview(-1, prefix, null);

        assertThat(result.totalArticles()).isEqualTo(3);
        assertThat(result.articleList()).hasSize(3);
        assertThat(result.currentPage()).isEqualTo(1);
    }

    @Test
    @TestTransaction
    void searchArticleOverview_pageOne_returnsFirstPage() {
        String prefix = "Paging one " + UUID.randomUUID();
        persistThreeArticles(prefix);

        var result = articleService.searchArticleOverview(1, prefix, null);

        assertThat(result.totalArticles()).isEqualTo(3);
        assertThat(result.articleList()).hasSize(3);
        assertThat(result.currentPage()).isEqualTo(1);
    }

    @Test
    @TestTransaction
    void searchArticleOverview_pageTwo_returnsEmptyList() {
        String prefix = "Paging two " + UUID.randomUUID();
        persistThreeArticles(prefix);

        var result = articleService.searchArticleOverview(2, prefix, null);

        assertThat(result.totalArticles()).isEqualTo(3);
        assertThat(result.articleList()).isEmpty();
        assertThat(result.currentPage()).isEqualTo(2);
    }

    @Test
    @TestTransaction
    void searchArticleOverview_pageOneJava_returnsAllJavaTaggedArticles() {
        persistTestArticle("Java article one", Set.of(TAG_JAVA));
        persistTestArticle("Java article two", Set.of(TAG_JAVA));
        persistTestArticle("NixOS article", Set.of(TAG_NIXOS));

        var result = articleService.searchArticleOverview(1, null, List.of(TAG_JAVA));

        assertThat(result.totalArticles()).isEqualTo(2);
        assertThat(result.articleList()).hasSize(2);
    }

    @Test
    @TestTransaction
    void searchArticleOverview_pageOneJavaWrongCase_returnsAllJavaTaggedArticles() {
        persistTestArticle("Java article one", Set.of(TAG_JAVA));
        persistTestArticle("Java article two", Set.of(TAG_JAVA));
        persistTestArticle("NixOS article", Set.of(TAG_NIXOS));

        var result = articleService.searchArticleOverview(1, null, List.of("jAVa"));

        assertThat(result.totalArticles()).isEqualTo(2);
        assertThat(result.articleList()).hasSize(2);
    }

    @Test
    @TestTransaction
    void searchArticleOverview_twoTagsJavaAndPerformance_returnsMatchingArticles() {
        persistTestArticle("Java article", Set.of(TAG_JAVA));
        persistTestArticle("Java and performance article", Set.of(TAG_JAVA, TAG_PERFORMANCE));
        persistTestArticle("Performance article", Set.of(TAG_PERFORMANCE));

        var result =
                articleService.searchArticleOverview(1, null, List.of(TAG_JAVA, TAG_PERFORMANCE));

        assertThat(result.totalArticles()).isEqualTo(1);
        assertThat(result.articleList()).hasSize(1);
        assertThat(result.articleList().get(0).title()).isEqualTo("Java and performance article");
    }

    @Test
    @TestTransaction
    void searchArticleOverview_twoTagsWrongCase_returnsMatchingArticles() {
        persistTestArticle("Java article", Set.of(TAG_JAVA));
        persistTestArticle("Java and performance article", Set.of("jAvA", "pErFoRmAnCe"));
        persistTestArticle("Performance article", Set.of(TAG_PERFORMANCE));

        var result = articleService.searchArticleOverview(1, null, List.of("jAvA", "pErFoRmAnCe"));

        assertThat(result.totalArticles()).isEqualTo(1);
        assertThat(result.articleList()).hasSize(1);
        assertThat(result.articleList().get(0).title()).isEqualTo("Java and performance article");
    }

    @Test
    @TestTransaction
    void searchArticleOverview_duplicateTags_treatedAsSingleTag() {
        persistTestArticle("Duplicate tag Java one", Set.of(TAG_JAVA));
        persistTestArticle("Duplicate tag Java two", Set.of(TAG_JAVA));
        persistTestArticle("Duplicate tag NixOS", Set.of(TAG_NIXOS));

        var result = articleService.searchArticleOverview(1, null, List.of(TAG_JAVA, TAG_JAVA));

        assertThat(result.totalArticles()).isEqualTo(2);
        assertThat(result.articleList()).hasSize(2);
    }

    @Test
    @TestTransaction
    void searchArticleOverview_emptyTagList_returnsAllArticles() {
        String prefix = "Empty tags " + UUID.randomUUID();
        persistTestArticle(prefix + " a", Set.of());
        persistTestArticle(prefix + " b", Set.of());

        var result = articleService.searchArticleOverview(1, prefix, List.of());

        assertThat(result.totalArticles()).isEqualTo(2);
        assertThat(result.articleList()).hasSize(2);
    }

    @Test
    @TestTransaction
    void searchArticleOverview_tagWithBlankStrings_ignoredReturnsAllArticles() {
        String prefix = "Blank tags " + UUID.randomUUID();
        persistTestArticle(prefix + " a", Set.of());
        persistTestArticle(prefix + " b", Set.of());

        var result = articleService.searchArticleOverview(1, prefix, List.of("", "  "));

        assertThat(result.totalArticles()).isEqualTo(2);
        assertThat(result.articleList()).hasSize(2);
    }

    @Test
    @TestTransaction
    void searchArticleOverview_nonexistentTag_returnsEmptyList() {
        String existingTag = "ExistingTag-" + UUID.randomUUID();
        persistTestArticle("Existing tag fixture " + existingTag, Set.of(existingTag));

        var result = articleService.searchArticleOverview(1, null, List.of("NonexistentTag"));

        assertThat(result.totalArticles()).isZero();
        assertThat(result.articleList()).isEmpty();
    }

    @Test
    @TestTransaction
    void searchArticleOverview_textAndTwoTags_returnsMatchingArticles() {
        persistTestArticle("Java 21 performance", Set.of(TAG_JAVA, TAG_PERFORMANCE));
        persistTestArticle("Java 21 basics", Set.of(TAG_JAVA));

        var result =
                articleService.searchArticleOverview(
                        1, "Java 21", List.of(TAG_JAVA, TAG_PERFORMANCE));

        assertThat(result.totalArticles()).isEqualTo(1);
        assertThat(result.articleList()).hasSize(1);
        assertThat(result.articleList().get(0).title()).isEqualTo("Java 21 performance");
    }

    @Test
    @TestTransaction
    void searchArticleOverview_barePercentSign_returnsOnlyLiteralMatch() {
        String marker = UUID.randomUUID().toString();
        String title = "Percent fixture " + marker + "%";
        persistTestArticle(title, Set.of());
        persistTestArticle("Percent control " + marker, Set.of());

        var result = articleService.searchArticleOverview(1, "%", null);

        assertThat(result.totalArticles()).isEqualTo(1);
        assertThat(result.articleList()).hasSize(1);
        assertThat(result.articleList().get(0).title()).isEqualTo(title);
    }

    @Test
    @TestTransaction
    void searchArticleOverview_bareUnderscore_returnsOnlyLiteralMatch() {
        String marker = UUID.randomUUID().toString();
        String title = "Underscore fixture " + marker + "_x";
        persistTestArticle(title, Set.of());
        persistTestArticle("Underscore control " + marker + "x", Set.of());

        var result = articleService.searchArticleOverview(1, "_", null);

        assertThat(result.totalArticles()).isEqualTo(1);
        assertThat(result.articleList()).hasSize(1);
        assertThat(result.articleList().get(0).title()).isEqualTo(title);
    }

    @Test
    @TestTransaction
    void searchArticleOverview_textWithPercentSign_returnsOnlyLiteralMatches() {
        String marker = UUID.randomUUID().toString();
        String title = "Percent match " + marker + " 100%";
        persistTestArticle(title, Set.of());
        persistTestArticle("Percent control " + marker + " 100x", Set.of());

        var result = articleService.searchArticleOverview(1, "100%", null);

        assertThat(result.totalArticles()).isEqualTo(1);
        assertThat(result.articleList()).hasSize(1);
        assertThat(result.articleList().get(0).title()).isEqualTo(title);
    }

    private Article persistTestArticle(String title, Set<String> tagNames) {
        return ArticleFixtures.persistInCurrentTransaction(title, tagNames);
    }

    private void persistThreeArticles(String prefix) {
        persistTestArticle(prefix + " a", Set.of());
        persistTestArticle(prefix + " b", Set.of());
        persistTestArticle(prefix + " c", Set.of());
    }

    @Test
    @TestTransaction
    void deleteArticleBySlug_nonExistentSlug_keepsArticle() {
        var article = persistTestArticle("Delete non-existent slug fixture", Set.of());

        articleService.deleteArticleBySlug("no-such-slug");

        assertThat(Article.count("slug = ?1", article.slug)).isEqualTo(1);
    }

    @Test
    @TestTransaction
    void deleteArticleBySlug_existingSlug_removesArticle() {
        var article = persistTestArticle("Delete existing slug fixture", Set.of());

        articleService.deleteArticleBySlug(article.slug);

        assertThat(Article.count("slug = ?1", article.slug)).isZero();
    }

    @Test
    @TestTransaction
    void editArticle_existingTitle_updatesArticle() {
        var title = "Weekend test article: 100%";
        var newSummary = "Another Summary";
        var article = persistTestArticle(title, Set.of());
        var articleDto =
                new ArticleDto(
                        article.title,
                        null,
                        article.logoUrl,
                        newSummary,
                        article.textContent,
                        article.createdAt,
                        article.updatedAt,
                        new HashSet<SourceDto>(),
                        new HashSet<TagDto>());
        var result = articleService.editArticle(articleDto, article.slug);

        assertThat(result.summary()).isEqualTo(newSummary);
    }

    @Test
    @TestTransaction
    void editArticle_nonExistentSlug_throwsNotFoundException() {
        var title = "Weekend test article: 100%";
        var articleDto =
                new ArticleDto(
                        title,
                        null,
                        "url",
                        "Another Summary",
                        "text",
                        LocalDateTime.now(),
                        LocalDateTime.now(),
                        new HashSet<SourceDto>(),
                        new HashSet<TagDto>());

        assertThatThrownBy(() -> articleService.editArticle(articleDto, "no-such-slug"))
                .isInstanceOf(NotFoundException.class);
    }

    @Test
    @TestTransaction
    void editArticle_duplicateTagNamesDifferentCase_persistsSingleTag() {
        var title = "Tag dedupe test article";
        var article = persistTestArticle(title, Set.of());
        Set<TagDto> tags =
                new HashSet<>(List.of(new TagDto("Neu"), new TagDto("neu"), new TagDto("NEU")));
        var articleDto =
                new ArticleDto(
                        article.title,
                        null,
                        article.logoUrl,
                        article.summary,
                        article.textContent,
                        article.createdAt,
                        article.updatedAt,
                        new HashSet<SourceDto>(),
                        tags);

        var result = articleService.editArticle(articleDto, article.slug);

        assertThat(result.tags()).hasSize(1);
        assertThat(result.tags().iterator().next().name()).isEqualToIgnoringCase("neu");
        assertThat(Tag.count("lower(name) = lower(?1)", "neu")).isEqualTo(1);
    }

    @Test
    @TestTransaction
    void editArticle_newSourceUrl_addsAndPersistsNewSource() {
        var title = "Source add test article";
        var article = persistTestArticle(title, Set.of());
        var oldSource = new Source();
        oldSource.article = article;
        oldSource.title = "Old source";
        oldSource.url = "https://api.idigath.com/old";
        oldSource.citation = "old citation";
        article.sources.add(oldSource);
        var newSourceDto =
                new SourceDto("New source", "https://api.idigath.com/new", "new citation");
        var articleDto =
                new ArticleDto(
                        article.title,
                        null,
                        article.logoUrl,
                        article.summary,
                        article.textContent,
                        article.createdAt,
                        article.updatedAt,
                        new HashSet<>(
                                Set.of(
                                        new SourceDto(
                                                "Old source",
                                                "https://api.idigath.com/old",
                                                "old citation"),
                                        newSourceDto)),
                        new HashSet<TagDto>());

        var result = articleService.editArticle(articleDto, article.slug);

        assertThat(result.sources()).hasSize(2);
        assertThat(result.sources().stream().map(SourceDto::url).toList())
                .containsExactlyInAnyOrder(
                        "https://api.idigath.com/old", "https://api.idigath.com/new");
        assertThat(Source.count("url = ?1", "https://api.idigath.com/new")).isEqualTo(1);
        assertThat(Source.count("url = ?1", "https://api.idigath.com/old")).isEqualTo(1);
    }

    @Test
    @TestTransaction
    void addNewArticle_validDto_persistsArticleWithSourceAndTag() {
        var dto =
                new ArticleDto(
                        "Brand new article",
                        null,
                        "https://api.idigath.com/logo.png",
                        "Summary",
                        "Text content",
                        null,
                        null,
                        new HashSet<>(
                                Set.of(
                                        new SourceDto(
                                                "Source",
                                                "https://api.idigath.com/src",
                                                "citation"))),
                        new HashSet<>(Set.of(new TagDto("NewTag"))));

        var result = articleService.addNewArticle(dto);

        assertThat(result.title()).isEqualTo("Brand new article");
        assertThat(result.slug()).isEqualTo("brand-new-article");
        assertThat(result.createdAt()).isNotNull();
        assertThat(result.updatedAt()).isNotNull();
        assertThat(result.sources()).hasSize(1);
        assertThat(result.tags()).hasSize(1);
        assertThat(Article.count("lower(title) = lower(?1)", "Brand new article")).isEqualTo(1);
        assertThat(Source.count("url = ?1", "https://api.idigath.com/src")).isEqualTo(1);
        assertThat(Tag.count("lower(name) = lower(?1)", "NewTag")).isEqualTo(1);
    }

    @Test
    @TestTransaction
    void addNewArticle_tagNameAlreadyExistsDifferentCase_reusesTagWithoutDuplicate() {
        var existingTag = new Tag();
        existingTag.name = "ReuseTag";
        existingTag.persist();
        var dto =
                new ArticleDto(
                        "Tag reuse article",
                        null,
                        "https://api.idigath.com/logo.png",
                        "Summary",
                        "Text content",
                        null,
                        null,
                        new HashSet<SourceDto>(),
                        new HashSet<>(Set.of(new TagDto("reusetag"))));

        var result = articleService.addNewArticle(dto);

        assertThat(result.tags()).hasSize(1);
        assertThat(result.tags().iterator().next().name()).isEqualToIgnoringCase("reusetag");
        assertThat(Tag.count("lower(name) = lower(?1)", "reusetag")).isEqualTo(1);
    }

    @Test
    @TestTransaction
    void addNewArticle_slugCollision_appendsNumericSuffix() {
        var first = dtoWithTitle("My Title");
        var second = dtoWithTitle("my-title");

        var firstResult = articleService.addNewArticle(first);
        var secondResult = articleService.addNewArticle(second);

        assertThat(firstResult.slug()).isEqualTo("my-title");
        assertThat(secondResult.slug()).isEqualTo("my-title-2");
        assertThat(Article.count("slug = ?1", "my-title")).isEqualTo(1);
        assertThat(Article.count("slug = ?1", "my-title-2")).isEqualTo(1);
    }

    private ArticleDto dtoWithTitle(String title) {
        return new ArticleDto(
                title,
                null,
                "https://api.idigath.com/logo.png",
                "Summary",
                "Text content",
                null,
                null,
                new HashSet<SourceDto>(),
                new HashSet<TagDto>());
    }
}
