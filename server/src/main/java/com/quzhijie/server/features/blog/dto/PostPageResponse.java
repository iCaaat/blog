package com.quzhijie.server.features.blog.dto;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.quzhijie.server.features.blog.entity.Post;

import java.util.List;

public record PostPageResponse(
        List<PostSummary> records,
        long page,
        long pageSize,
        long total,
        long pages
) {
    public static PostPageResponse from(IPage<Post> result) {
        return new PostPageResponse(
                result.getRecords().stream().map(PostSummary::from).toList(),
                result.getCurrent(),
                result.getSize(),
                result.getTotal(),
                result.getPages()
        );
    }
}
