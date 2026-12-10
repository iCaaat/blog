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
        LocalDateTime publishedAt
) {
    public static PostSummary from(Post post) {
        return new PostSummary(
                post.getSlug(),
                post.getTitle(),
                post.getCategory(),
                post.getExcerpt(),
                post.getCoverUrl(),
                post.getCoverAlt(),
                post.getPublishedAt()
        );
    }
}
