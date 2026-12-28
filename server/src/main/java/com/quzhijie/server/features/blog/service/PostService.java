package com.quzhijie.server.features.blog.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.quzhijie.server.features.blog.dto.PostStats;
import com.quzhijie.server.features.blog.entity.Post;
import com.quzhijie.server.features.blog.mapper.PostMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.Year;
import java.time.ZoneOffset;
import java.util.List;

@Service
@RequiredArgsConstructor
public class PostService {

    private final PostMapper postMapper;

    public List<String> listPublishedCategories() {
        return postMapper.selectPublishedCategories();
    }

    public PostStats publishedStats() {
        Long totalCount = postMapper.selectCount(new LambdaQueryWrapper<Post>()
                .eq(Post::getStatus, "published"));
        LocalDateTime startOfYear = Year.now(ZoneOffset.UTC).atDay(1).atStartOfDay();
        LocalDateTime startOfNextYear = startOfYear.plusYears(1);
        Long yearCount = postMapper.selectCount(new LambdaQueryWrapper<Post>()
                .eq(Post::getStatus, "published")
                .ge(Post::getPublishedAt, startOfYear)
                .lt(Post::getPublishedAt, startOfNextYear));
        return new PostStats(
                totalCount != null ? totalCount : 0L,
                yearCount != null ? yearCount : 0L
        );
    }

    public IPage<Post> listPublished(long pageNumber, long pageSize, String category) {
        Page<Post> page = new Page<>(pageNumber, pageSize);
        LambdaQueryWrapper<Post> query = new LambdaQueryWrapper<Post>()
                .eq(Post::getStatus, "published")
                .eq(category != null && !category.isBlank(), Post::getCategory, category)
                .orderByDesc(Post::getPublishedAt)
                .orderByDesc(Post::getId);
        return postMapper.selectPage(page, query);
    }

    public Post findPublishedBySlug(String slug) {
        LambdaQueryWrapper<Post> query = new LambdaQueryWrapper<Post>()
                .eq(Post::getSlug, slug)
                .eq(Post::getStatus, "published")
                .last("LIMIT 1");
        return postMapper.selectOne(query);
    }
}
