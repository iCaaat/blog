package com.quzhijie.server.features.blog.dto;

import com.quzhijie.server.features.blog.entity.Post;

import java.time.LocalDateTime;

public record PostDetail(
        String slug,
        String title,
        String category,
        String excerpt,
        String bodyMarkdown,
        String coverUrl,
        String coverAlt,
        LocalDateTime publishedAt,
        LocalDateTime updatedAt
) {
    public static PostDetail from(Post post) {
        return new PostDetail(
                post.getSlug(),
                post.getTitle(),
                post.getCategory(),
                post.getExcerpt(),
                post.getBodyMarkdown(),
                post.getCoverUrl(),
                post.getCoverAlt(),
                post.getPublishedAt(),
                post.getUpdatedAt()
        );
    }
}
