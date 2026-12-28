package com.quzhijie.server.features.blog.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.quzhijie.server.features.blog.dto.PostStats;
import com.quzhijie.server.features.blog.entity.Post;
import com.quzhijie.server.features.blog.mapper.PostMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PostServiceTest {

    @Mock
    private PostMapper postMapper;

    @InjectMocks
    private PostService postService;

    @Test
    void listsPublishedPostsByPublicationTime() {
        Post post = new Post();
        post.setSlug("first-post");
        post.setTitle("第一篇文章");
        post.setStatus("published");

        IPage<Post> page = new Page<>(1, 10);
        page.setRecords(List.of(post));
        page.setTotal(1);
        when(postMapper.selectPage(any(), any())).thenReturn(page);

        IPage<Post> result = postService.listPublished(1, 10, null);

        assertThat(result.getRecords()).containsExactly(post);
        verify(postMapper).selectPage(any(), any());
    }

    @Test
    void countsPublishedTotalAndCurrentYearPosts() {
        when(postMapper.selectCount(any())).thenReturn(12L, 4L);

        PostStats stats = postService.publishedStats();

        assertThat(stats.total()).isEqualTo(12L);
        assertThat(stats.thisYear()).isEqualTo(4L);
    }
}
