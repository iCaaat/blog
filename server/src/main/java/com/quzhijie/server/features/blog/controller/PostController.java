package com.quzhijie.server.features.blog.controller;

import com.quzhijie.server.features.blog.dto.PostDetail;
import com.quzhijie.server.features.blog.dto.PostPageResponse;
import com.quzhijie.server.features.blog.dto.PostStats;
import com.quzhijie.server.features.blog.service.PostService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import java.util.List;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api")
public class PostController {

    private final PostService postService;

    @GetMapping("/posts")
    public PostPageResponse list(
            @RequestParam(defaultValue = "1") long page,
            @RequestParam(defaultValue = "10") long size,
            @RequestParam(required = false) String category
    ) {
        if (page < 1 || size < 1 || size > 50) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "分页参数不合法");
        }
        return PostPageResponse.from(postService.listPublished(page, size, category));
    }

    @GetMapping("/post-categories")
    public List<String> categories() {
        return postService.listPublishedCategories();
    }

    @GetMapping("/post-stats")
    public PostStats stats() {
        return postService.publishedStats();
    }

    @GetMapping("/posts/{slug}")
    public PostDetail detail(@PathVariable String slug) {
        var post = postService.findPublishedBySlug(slug);
        if (post == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "文章不存在");
        }
        return PostDetail.from(post);
    }
}
