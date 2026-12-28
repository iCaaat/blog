package com.quzhijie.server.features.blog.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.quzhijie.server.features.blog.dto.PostStats;
import com.quzhijie.server.features.blog.entity.Post;
import com.quzhijie.server.features.blog.service.PostService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class PostControllerTest {

    @Mock
    private PostService postService;

    @InjectMocks
    private PostController postController;

    @Test
    void returnsPublishedPostList() throws Exception {
        Post post = new Post();
        post.setSlug("first-post");
        post.setTitle("第一篇文章");
        post.setBodyMarkdown("这是一段测试文章正文，".repeat(80));
        post.setStatus("published");

        Page<Post> page = new Page<>(1, 10);
        page.setRecords(java.util.List.of(post));
        page.setTotal(1);
        when(postService.listPublished(1, 10, null)).thenReturn(page);

        mockMvc().perform(get("/api/posts"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.records[0].slug").value("first-post"))
                .andExpect(jsonPath("$.records[0].readingMinutes").value(3))
                .andExpect(jsonPath("$.total").value(1));
    }

    @Test
    void returnsPublishedPostStatistics() throws Exception {
        when(postService.publishedStats()).thenReturn(new PostStats(24, 9));

        mockMvc().perform(get("/api/post-stats"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(24))
                .andExpect(jsonPath("$.thisYear").value(9));
    }

    @Test
    void forwardsCategoryAndPageToTheArticleQuery() throws Exception {
        Page<Post> page = new Page<>(2, 10);
        page.setTotal(11);
        when(postService.listPublished(2, 10, "技术")).thenReturn(page);

        mockMvc().perform(get("/api/posts").param("category", "技术").param("page", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page").value(2))
                .andExpect(jsonPath("$.total").value(11));
    }

    @Test
    void returnsNotFoundForMissingPost() throws Exception {
        when(postService.findPublishedBySlug("missing")).thenReturn(null);

        mockMvc().perform(get("/api/posts/missing"))
                .andExpect(status().isNotFound());
    }

    private MockMvc mockMvc() {
        return MockMvcBuilders.standaloneSetup(postController).build();
    }
}
