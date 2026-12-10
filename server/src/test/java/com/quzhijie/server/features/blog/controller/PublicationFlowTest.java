package com.quzhijie.server.features.blog.controller;

import org.junit.jupiter.api.Test;
import com.jayway.jsonpath.JsonPath;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import java.util.UUID;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.hamcrest.Matchers.hasItem;

@SpringBootTest
class PublicationFlowTest {
    private static final boolean MYSQL = "true".equals(System.getenv("BLOG_TEST_DATABASE"));

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private JdbcTemplate jdbc;

    @DynamicPropertySource
    static void database(DynamicPropertyRegistry registry) {
        if (!MYSQL) {
            registry.add("spring.datasource.url", () -> "jdbc:h2:mem:publication;MODE=MySQL;DB_CLOSE_DELAY=-1");
            registry.add("spring.datasource.username", () -> "sa");
            registry.add("spring.datasource.password", () -> "");
        }
    }

    @Test
    @Transactional
    void savesPublishesUpdatesAndWithdrawsAPost() throws Exception {
        if (!MYSQL) {
            jdbc.execute("""
                    CREATE TABLE posts (
                        id BIGINT AUTO_INCREMENT PRIMARY KEY,
                        slug VARCHAR(160) NOT NULL UNIQUE, title VARCHAR(200) NOT NULL,
                        category VARCHAR(80) NOT NULL, excerpt VARCHAR(500) NOT NULL,
                        body_markdown MEDIUMTEXT NOT NULL, cover_url VARCHAR(512), cover_alt VARCHAR(255),
                        status VARCHAR(12) NOT NULL, published_at TIMESTAMP(3),
                        created_at TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
                        updated_at TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
                        CHECK ((status = 'draft' AND published_at IS NULL)
                            OR (status = 'published' AND published_at IS NOT NULL))
                    )
                    """);
        }
        var mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        var admin = user("publication-test").roles("ADMIN");
        String slug = "publication-flow-" + UUID.randomUUID();
        String title = "Publication flow " + slug;
        String category = "Category " + slug;
        String article = """
                {"slug":"%s","title":"%s","category":"%s","excerpt":"Summary",
                 "bodyMarkdown":"## Draft text","coverUrl":"/images/mountain-lake.jpg"}
                """.formatted(slug, title, category);
        String publicPath = "/api/posts/" + slug;

        mvc.perform(get("/api/admin/posts")).andExpect(status().isUnauthorized());
        var draft = mvc.perform(post("/api/admin/posts").with(admin)
                        .contentType(MediaType.APPLICATION_JSON).content(article))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("draft"))
                .andReturn().getResponse().getContentAsString();
        String id = JsonPath.read(draft, "$.id");
        String adminPath = "/api/admin/posts/" + id;

        mvc.perform(get(publicPath)).andExpect(status().isNotFound());
        mvc.perform(get("/api/admin/posts").with(admin).param("category", category).param("status", "draft"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.records[0].id").value(id));
        mvc.perform(post("/api/admin/posts").with(admin)
                        .contentType(MediaType.APPLICATION_JSON).content(article))
                .andExpect(status().isConflict());
        mvc.perform(post(adminPath + "/publish").with(admin))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("published"));
        mvc.perform(get("/api/posts").param("category", category).param("size", "2"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.records[0].slug").value(slug));
        mvc.perform(get("/api/post-categories"))
                .andExpect(status().isOk()).andExpect(jsonPath("$").value(hasItem(category)));
        mvc.perform(get(publicPath)).andExpect(status().isOk())
                .andExpect(jsonPath("$.bodyMarkdown").value("## Draft text"));
        mvc.perform(put(adminPath).with(admin).contentType(MediaType.APPLICATION_JSON)
                        .content(article.replace("Draft text", "Updated text")
                                .replace("\"/images/mountain-lake.jpg\"", "null")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("published"));
        mvc.perform(get(publicPath)).andExpect(status().isOk())
                .andExpect(jsonPath("$.coverUrl").doesNotExist())
                .andExpect(jsonPath("$.bodyMarkdown").value("## Updated text"));
        mvc.perform(post(adminPath + "/unpublish").with(admin))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("draft"))
                .andExpect(jsonPath("$.publishedAt").doesNotExist());
        mvc.perform(get(publicPath)).andExpect(status().isNotFound());
    }
}
