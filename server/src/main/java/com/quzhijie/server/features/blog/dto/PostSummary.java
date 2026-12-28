package com.quzhijie.server.features.blog.dto;

import com.quzhijie.server.features.blog.entity.Post;

import java.time.LocalDateTime;

public record PostSummary(
        String slug,
        String title,
        String category,
        String excerpt,
        String coverUrl,
        String coverAlt,
        LocalDateTime publishedAt,
        int readingMinutes
) {
    private static final double CHARS_PER_MINUTE = 350.0;

    public static PostSummary from(Post post) {
        return new PostSummary(
                post.getSlug(),
                post.getTitle(),
                post.getCategory(),
                post.getExcerpt(),
                post.getCoverUrl(),
                post.getCoverAlt(),
                post.getPublishedAt(),
                estimateReadingMinutes(post)
        );
    }

    static int estimateReadingMinutes(Post post) {
        String source = post.getBodyMarkdown();
        if (source == null || source.isBlank()) {
            source = post.getExcerpt();
        }
        if (source == null || source.isBlank()) {
            return 1;
        }
        String compact = source
                .replaceAll("!\\[[^\\]]*\\]\\([^)]*\\)", "")
                .replaceAll("https?://\\S+", "")
                .replaceAll("\\s+", "");
        if (compact.isEmpty()) {
            return 1;
        }
        return Math.max(1, (int) Math.ceil(compact.length() / CHARS_PER_MINUTE));
    }
}
