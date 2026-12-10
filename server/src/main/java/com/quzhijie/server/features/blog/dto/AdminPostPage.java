package com.quzhijie.server.features.blog.dto;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.quzhijie.server.features.blog.entity.Post;
import java.time.LocalDateTime;
import java.util.List;

public record AdminPostPage(
        List<Row> records, long page, long pages, long total, Counts counts, List<String> categories
) {
    public static AdminPostPage from(IPage<Post> page, Counts counts, List<String> categories) {
        var records = page.getRecords().stream().map(post -> new Row(post.getId().toString(),
                post.getTitle(), post.getCategory(), post.getStatus(), post.getUpdatedAt())).toList();
        return new AdminPostPage(records, page.getCurrent(), page.getPages(), page.getTotal(), counts, categories);
    }

    public record Row(String id, String title, String category, String status, LocalDateTime updatedAt) {
    }

    public record Counts(long draft, long published) {
    }
}
