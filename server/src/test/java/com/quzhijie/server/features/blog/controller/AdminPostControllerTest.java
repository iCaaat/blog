package com.quzhijie.server.features.blog.controller;

import com.quzhijie.server.features.blog.entity.Post;
import com.quzhijie.server.features.blog.service.AdminPostService;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class AdminPostControllerTest {
    private final AdminPostService posts = mock(AdminPostService.class);
    private final MockMvc mvc = MockMvcBuilders.standaloneSetup(new AdminPostController(posts)).build();

    @Test
    void createsADraftWithItsEditingIdentifier() throws Exception {
        Post draft = new Post();
        draft.setId(12L);
        draft.setSlug("first-post");
        draft.setStatus("draft");
        when(posts.create(any())).thenReturn(draft);

        mvc.perform(post("/api/admin/posts").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":"First post","slug":"first-post","category":"Notes",
                                 "excerpt":"A summary","bodyMarkdown":"## Text"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value("12"))
                .andExpect(jsonPath("$.status").value("draft"));
    }

    @Test
    void rejectsInvalidSlugs() throws Exception {
        mvc.perform(post("/api/admin/posts").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":"First post","slug":"bad slug","category":"Notes",
                                 "excerpt":"A summary","bodyMarkdown":"## Text"}
                                """))
                .andExpect(status().isBadRequest());
    }

}
