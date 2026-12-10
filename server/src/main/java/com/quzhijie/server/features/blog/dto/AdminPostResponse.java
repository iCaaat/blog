package com.quzhijie.server.features.blog.dto;

import com.quzhijie.server.features.blog.entity.Post;
import java.time.LocalDateTime;

public record AdminPostResponse(
        String id, String slug, String title, String category, String excerpt,
        String bodyMarkdown, String coverUrl, String coverAlt, String status,
        LocalDateTime publishedAt, LocalDateTime updatedAt
) {
    public static AdminPostResponse from(Post post) {
        return new AdminPostResponse(post.getId().toString(), post.getSlug(), post.getTitle(),
                post.getCategory(), post.getExcerpt(), post.getBodyMarkdown(),
                post.getCoverUrl(), post.getCoverAlt(), post.getStatus(),
                post.getPublishedAt(), post.getUpdatedAt());
    }
}
