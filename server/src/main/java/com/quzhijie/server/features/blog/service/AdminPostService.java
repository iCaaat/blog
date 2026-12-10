package com.quzhijie.server.features.blog.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.quzhijie.server.features.blog.dto.AdminPostPage;
import com.quzhijie.server.features.blog.dto.PostWriteRequest;
import com.quzhijie.server.features.blog.entity.Post;
import com.quzhijie.server.features.blog.mapper.PostMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.server.ResponseStatusException;

import java.net.URI;
import java.time.LocalDateTime;
import java.time.ZoneOffset;

@Service
@RequiredArgsConstructor
public class AdminPostService {
    private static final String DRAFT = "draft";
    private static final String PUBLISHED = "published";

    private final PostMapper posts;
    private final ArticleImageService images;

    @Transactional(readOnly = true)
    public AdminPostPage list(int page, int size, String status, String category) {
        if (page < 1 || size < 1 || size > 50
                || (StringUtils.hasText(status) && !DRAFT.equals(status) && !PUBLISHED.equals(status))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "分页参数或文章状态无效");
        }
        var query = Wrappers.<Post>lambdaQuery()
                .select(Post::getId, Post::getTitle, Post::getCategory, Post::getStatus, Post::getUpdatedAt)
                .eq(StringUtils.hasText(status), Post::getStatus, status)
                .eq(StringUtils.hasText(category), Post::getCategory, category)
                .orderByDesc(Post::getUpdatedAt, Post::getId);
        var result = posts.selectPage(new Page<>(page, size), query);
        var counts = new AdminPostPage.Counts(count(DRAFT), count(PUBLISHED));
        return AdminPostPage.from(result, counts, posts.selectCategories());
    }

    public Post find(long id) {
        return requirePost(posts.selectById(id));
    }

    @Transactional
    public Post create(PostWriteRequest request) {
        var post = new Post();
        applyContent(post, request);
        post.setStatus(DRAFT);
        try {
            posts.insert(post);
        } catch (DuplicateKeyException exception) {
            throw slugConflict();
        }
        return find(post.getId());
    }

    @Transactional
    public Post update(long id, PostWriteRequest request) {
        Post post = lockPost(id);
        if (PUBLISHED.equals(post.getStatus())) {
            if (!post.getSlug().equals(request.slug())) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "请先撤回文章，再修改链接标识");
            }
            requirePublishable(request.excerpt(), request.bodyMarkdown());
        }
        applyContent(post, request);
        try {
            posts.update(Wrappers.<Post>lambdaUpdate()
                    .eq(Post::getId, id)
                    .set(Post::getSlug, post.getSlug())
                    .set(Post::getTitle, post.getTitle())
                    .set(Post::getCategory, post.getCategory())
                    .set(Post::getExcerpt, post.getExcerpt())
                    .set(Post::getBodyMarkdown, post.getBodyMarkdown())
                    .set(Post::getCoverUrl, post.getCoverUrl())
                    .set(Post::getCoverAlt, post.getCoverAlt()));
        } catch (DuplicateKeyException exception) {
            throw slugConflict();
        }
        return find(id);
    }

    @Transactional
    public Post publish(long id) {
        Post post = lockPost(id);
        if (PUBLISHED.equals(post.getStatus())) {
            return post;
        }
        requirePublishable(post.getExcerpt(), post.getBodyMarkdown());
        return changeStatus(id, PUBLISHED, LocalDateTime.now(ZoneOffset.UTC));
    }

    @Transactional
    public Post unpublish(long id) {
        Post post = lockPost(id);
        return DRAFT.equals(post.getStatus()) ? post : changeStatus(id, DRAFT, null);
    }

    private Post changeStatus(long id, String status, LocalDateTime publishedAt) {
        posts.update(Wrappers.<Post>lambdaUpdate().eq(Post::getId, id)
                .set(Post::getStatus, status)
                .set(Post::getPublishedAt, publishedAt));
        return find(id);
    }

    private Post lockPost(long id) {
        return requirePost(posts.selectOne(Wrappers.<Post>lambdaQuery()
                .eq(Post::getId, id).last("FOR UPDATE")));
    }

    private Post requirePost(Post post) {
        if (post == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "文章不存在");
        }
        return post;
    }

    private long count(String status) {
        return posts.selectCount(Wrappers.<Post>lambdaQuery().eq(Post::getStatus, status));
    }

    private void applyContent(Post post, PostWriteRequest request) {
        post.setTitle(request.title().strip());
        post.setSlug(request.slug());
        post.setCategory(request.category().strip());
        post.setExcerpt(request.excerpt().strip());
        post.setBodyMarkdown(request.bodyMarkdown());
        post.setCoverUrl(coverUrl(request.coverUrl()));
        post.setCoverAlt(StringUtils.hasText(request.coverAlt()) ? request.coverAlt().strip() : null);
    }

    private String coverUrl(String value) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        String url = value.strip();
        try {
            URI uri = URI.create(url);
            if ((url.startsWith("/") && !url.startsWith("//"))
                    || (uri.getHost() != null && ("http".equalsIgnoreCase(uri.getScheme())
                    || "https".equalsIgnoreCase(uri.getScheme())))) {
                return url;
            }
        } catch (IllegalArgumentException ignored) {
        }
        throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "封面地址须为站内绝对路径或 HTTP(S) 网址");
    }

    private void requirePublishable(String excerpt, String body) {
        if (!StringUtils.hasText(excerpt) || !StringUtils.hasText(body)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "发布文章前请填写摘要和正文");
        }
        images.requireAvailable(body);
    }

    private ResponseStatusException slugConflict() {
        return new ResponseStatusException(HttpStatus.CONFLICT, "链接标识已被使用");
    }
}
