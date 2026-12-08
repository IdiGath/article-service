package de.idigath.testsupport;

import de.idigath.entity.Article;
import de.idigath.entity.Tag;
import io.quarkus.narayana.jta.QuarkusTransaction;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** Shared article fixtures for service- and HTTP-level integration tests. */
public final class ArticleFixtures {

    public static final String TEST_LOGO_URL = "https://api.idigath.com/logos/test.png";
    public static final String TEST_SUMMARY = "Test summary";
    public static final String TEST_CONTENT = "Test content";

    private ArticleFixtures() {}

    /**
     * Persists an article in the caller's current transaction. Requires an active transaction, e.g.
     * a test annotated with {@code @TestTransaction}.
     *
     * @return the persisted article entity
     */
    public static Article persistInCurrentTransaction(String title, Set<String> tagNames) {
        Article article = newArticle(title, tagNames);
        article.persist();
        return article;
    }

    /**
     * Persists an article in its own transaction and returns its slug. Intended for HTTP tests,
     * where requests run outside the test transaction.
     *
     * @return the generated article slug
     */
    public static String persistCommitted(String title, String... tagNames) {
        String slug = slugify(title);
        Set<String> distinctTags = new LinkedHashSet<>(List.of(tagNames));
        QuarkusTransaction.requiringNew().run(() -> newArticle(title, distinctTags).persist());
        return slug;
    }

    /** Converts a title to the lowercase, dash-separated slug used by the application. */
    public static String slugify(String title) {
        return title.toLowerCase().replaceAll("[^\\p{L}\\p{N}]+", "-").replaceAll("^-+|-+$", "");
    }

    private static Article newArticle(String title, Set<String> tagNames) {
        Article article = new Article();
        article.title = title;
        article.slug = slugify(title);
        article.logoUrl = TEST_LOGO_URL;
        article.summary = TEST_SUMMARY;
        article.textContent = TEST_CONTENT;
        for (String tagName : tagNames) {
            article.tags.add(findOrCreateTag(tagName));
        }
        return article;
    }

    private static Tag findOrCreateTag(String name) {
        return Tag.findByNameOptional(name)
                .orElseGet(() -> {
                    Tag tag = new Tag();
                    tag.name = name;
                    tag.persist();
                    return tag;
                });
    }
}
