package com.quzhijie.server.features.files;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:file-management;MODE=MySQL;DB_CLOSE_DELAY=-1",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "app.storage.max-file-size=2048B",
        "app.storage.max-image-size=1024B"
})
class FileManagementTest {
    private static final String FILES = "/api/admin/files";
    private static final String FOLDERS = "/api/admin/file-folders";

    @TempDir
    static Path storage;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private WebApplicationContext context;

    private MockMvc mvc;

    @DynamicPropertySource
    static void storageRoot(DynamicPropertyRegistry registry) {
        registry.add("app.storage.root", () -> storage.toString());
    }

    @BeforeEach
    void resetData() throws Exception {
        jdbc.execute("DROP TABLE IF EXISTS stored_files");
        jdbc.execute("DROP TABLE IF EXISTS file_folders");
        jdbc.execute("""
                CREATE TABLE file_folders (
                    id CHAR(36) PRIMARY KEY, parent_id CHAR(36) REFERENCES file_folders(id),
                    name VARCHAR(255) NOT NULL, created_at DATETIME(3) DEFAULT CURRENT_TIMESTAMP NOT NULL
                )
                """);
        jdbc.execute("""
                CREATE TABLE stored_files (
                    id CHAR(36) PRIMARY KEY, folder_id CHAR(36) REFERENCES file_folders(id),
                    original_name VARCHAR(255) NOT NULL, storage_key CHAR(36) UNIQUE NOT NULL,
                    content_type VARCHAR(100) NOT NULL, size_bytes BIGINT NOT NULL,
                    sha256 CHAR(64), purpose VARCHAR(32) NOT NULL, visibility VARCHAR(12) NOT NULL,
                    state VARCHAR(12) NOT NULL, created_at DATETIME(3) DEFAULT CURRENT_TIMESTAMP NOT NULL,
                    updated_at DATETIME(3) DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP NOT NULL
                )
                """);
        try (var objects = Files.list(storage)) {
            for (Path object : objects.toList()) Files.delete(object);
        }
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
    }

    @Test
    void privateDownloadIsProtectedAndPublicDownloadSupportsRanges() throws Exception {
        byte[] data = "abcdef".getBytes(StandardCharsets.UTF_8);
        String id = id(mvc.perform(multipart(FILES)
                        .file(new MockMultipartFile("file", "中文.txt", "text/plain", data)).with(user("admin").roles("ADMIN")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.visibility").value("PRIVATE"))
                .andExpect(jsonPath("$.storageKey").doesNotExist())
                .andReturn());
        String adminDownload = FILES + "/" + id + "/download";
        String publicDownload = "/api/files/" + id + "/download";
        mvc.perform(get(adminDownload)).andExpect(status().isUnauthorized());
        mvc.perform(get(adminDownload).with(user("reader").roles("USER"))).andExpect(status().isForbidden());
        mvc.perform(get(publicDownload)).andExpect(status().isNotFound());
        mvc.perform(get(adminDownload).with(user("admin").roles("ADMIN")))
                .andExpect(status().isOk()).andExpect(content().bytes(data));

        visibility(id, "PUBLIC");
        mvc.perform(head(publicDownload)).andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CONTENT_LENGTH, "6"))
                .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION, containsString("filename*=")))
                .andExpect(content().bytes(new byte[0]));
        mvc.perform(get(publicDownload).header(HttpHeaders.RANGE, "bytes=1-3"))
                .andExpect(status().isPartialContent()).andExpect(content().string("bcd"))
                .andExpect(header().string(HttpHeaders.CONTENT_RANGE, "bytes 1-3/6"));
        mvc.perform(get(publicDownload).header(HttpHeaders.RANGE, "bytes=-2"))
                .andExpect(status().isPartialContent()).andExpect(content().string("ef"));
        mvc.perform(get(publicDownload).header(HttpHeaders.RANGE, "bytes=6-8"))
                .andExpect(status().isRequestedRangeNotSatisfiable())
                .andExpect(header().string(HttpHeaders.CONTENT_RANGE, "bytes */6"));
        visibility(id, "PRIVATE");
        mvc.perform(get(publicDownload)).andExpect(status().isNotFound());
    }

    @Test
    void organizesFilesByFolderAndDeletesTheStoredBytes() throws Exception {
        String parent = createFolder(null, "资料");
        String child = createFolder(parent, "项目");
        mvc.perform(get(FOLDERS).param("parentId", parent).with(user("admin").roles("ADMIN")))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].id").value(child));
        String id = id(mvc.perform(multipart(FILES)
                        .file(new MockMultipartFile("file", "one.txt", "text/plain", new byte[]{1, 2}))
                        .param("folderId", child).with(user("admin").roles("ADMIN")))
                .andExpect(status().isCreated()).andReturn());
        mvc.perform(patch(FILES + "/" + id + "/name").with(user("admin").roles("ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"100%资料.txt\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.name").value("100%资料.txt"));
        mvc.perform(get(FILES).param("folderId", child).param("q", "%").param("size", "1")
                        .with(user("admin").roles("ADMIN")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.total").value(1))
                .andExpect(jsonPath("$.records[0].id").value(id));
        mvc.perform(patch(FILES + "/" + id + "/folder").with(user("admin").roles("ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.folderId").doesNotExist());
        mvc.perform(get(FILES).with(user("admin").roles("ADMIN")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.records[0].id").value(id));
        mvc.perform(delete(FILES + "/" + id).with(user("admin").roles("ADMIN")))
                .andExpect(status().isNoContent());
        mvc.perform(delete(FILES + "/" + id).with(user("admin").roles("ADMIN")))
                .andExpect(status().isNoContent());
        assertStorageIsEmpty();
    }

    @Test
    void validatesImageContentAndRejectsOversizeUploads() throws Exception {
        byte[] plain = "not an image".getBytes(StandardCharsets.UTF_8);
        mvc.perform(multipart(FILES).file(new MockMultipartFile("file", "fake.png", "image/png", plain))
                        .param("purpose", "ARTICLE_IMAGE").with(user("admin").roles("ADMIN")))
                .andExpect(status().isUnsupportedMediaType());
        mvc.perform(multipart(FILES).file(new MockMultipartFile("file", "large.bin", null, new byte[2049]))
                        .with(user("admin").roles("ADMIN")))
                .andExpect(status().isPayloadTooLarge());
        assertStorageIsEmpty();

        var png = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(1, 1, BufferedImage.TYPE_INT_RGB), "png", png);
        String image = id(mvc.perform(multipart(FILES)
                        .file(new MockMultipartFile("file", "chart.png", "application/octet-stream", png.toByteArray()))
                        .param("purpose", "ARTICLE_IMAGE").with(user("admin").roles("ADMIN")))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.contentType").value("image/png")).andReturn());
        visibility(image, "PUBLIC");
        mvc.perform(get("/api/files/" + image + "/preview"))
                .andExpect(status().isOk()).andExpect(content().contentType("image/png"))
                .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION, containsString("inline")))
                .andExpect(content().bytes(png.toByteArray()));
    }

    @Test
    void servesAnArticleImageOnlyWhenItIsReferencedByThatPublishedArticle() throws Exception {
        jdbc.execute("""
                CREATE TABLE IF NOT EXISTS posts (
                    id BIGINT AUTO_INCREMENT PRIMARY KEY, slug VARCHAR(160) UNIQUE NOT NULL,
                    title VARCHAR(200) NOT NULL, category VARCHAR(80) NOT NULL, excerpt VARCHAR(500) NOT NULL,
                    body_markdown MEDIUMTEXT NOT NULL, cover_url VARCHAR(512), cover_alt VARCHAR(255),
                    status VARCHAR(12) NOT NULL, published_at TIMESTAMP(3),
                    created_at TIMESTAMP(3) DEFAULT CURRENT_TIMESTAMP(3) NOT NULL,
                    updated_at TIMESTAMP(3) DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) NOT NULL
                )
                """);
        var png = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(1, 1, BufferedImage.TYPE_INT_RGB), "png", png);
        byte[] image = png.toByteArray();
        var admin = user("admin").roles("ADMIN");
        String imageId = id(mvc.perform(multipart(FILES)
                        .file(new MockMultipartFile("file", "draft.png", "image/png", image))
                        .param("purpose", "ARTICLE_IMAGE").with(admin))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.visibility").value("PRIVATE")).andReturn());
        String unrelated = id(mvc.perform(multipart(FILES)
                        .file(new MockMultipartFile("file", "unrelated.png", "image/png", image))
                        .param("purpose", "ARTICLE_IMAGE").with(admin))
                .andExpect(status().isCreated()).andReturn());
        String slug = "article-images-" + UUID.randomUUID();
        String payload = """
                {"title":"Article image","category":"Test","slug":"%s","excerpt":"Summary",
                 "bodyMarkdown":"![Chart][chart]\\n\\n[chart]: article-image:%s\\n\\n`![example](article-image:%s)`"}
                """.formatted(slug, imageId, unrelated);
        String postId = id(mvc.perform(post("/api/admin/posts").with(admin)
                        .contentType(MediaType.APPLICATION_JSON).content(payload))
                .andExpect(status().isCreated()).andReturn());
        String publicPath = "/api/posts/" + slug + "/images/";
        String adminPost = "/api/admin/posts/" + postId;
        var previewPath = FILES + "/" + imageId + "/preview";
        mvc.perform(get(previewPath)).andExpect(status().isUnauthorized());
        mvc.perform(get(previewPath).with(admin)).andExpect(status().isOk()).andExpect(content().bytes(image));
        mvc.perform(get(publicPath + imageId)).andExpect(status().isNotFound());

        mvc.perform(post(adminPost + "/publish").with(admin)).andExpect(status().isOk());
        mvc.perform(get(publicPath + imageId)).andExpect(status().isOk())
                .andExpect(content().contentType("image/png")).andExpect(content().bytes(image));
        mvc.perform(head(publicPath + imageId)).andExpect(status().isOk())
                .andExpect(header().longValue(HttpHeaders.CONTENT_LENGTH, image.length));
        mvc.perform(get(publicPath + unrelated)).andExpect(status().isNotFound());
        mvc.perform(get("/api/files/" + imageId + "/download")).andExpect(status().isNotFound());
        mvc.perform(put(adminPost).with(admin).contentType(MediaType.APPLICATION_JSON)
                        .content(payload.replace(imageId, UUID.randomUUID().toString())))
                .andExpect(status().isConflict());
        mvc.perform(get(publicPath + imageId)).andExpect(status().isOk());

        mvc.perform(post(adminPost + "/unpublish").with(admin)).andExpect(status().isOk());
        mvc.perform(get(publicPath + imageId)).andExpect(status().isNotFound());
        mvc.perform(get(previewPath).with(admin)).andExpect(status().isOk());
    }

    private String createFolder(String parent, String name) throws Exception {
        String body = parent == null ? "{\"name\":\"%s\"}".formatted(name)
                : "{\"name\":\"%s\",\"parentId\":\"%s\"}".formatted(name, parent);
        return id(mvc.perform(post(FOLDERS).with(user("admin").roles("ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated()).andReturn());
    }

    private String id(MvcResult result) throws Exception {
        return JsonPath.read(result.getResponse().getContentAsString(), "$.id");
    }

    private void visibility(String id, String value) throws Exception {
        mvc.perform(patch(FILES + "/" + id + "/visibility").with(user("admin").roles("ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"visibility\":\"%s\"}".formatted(value)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.visibility").value(value));
    }

    private void assertStorageIsEmpty() throws Exception {
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM stored_files", Integer.class)).isZero();
        try (var objects = Files.list(storage)) {
            assertThat(objects.count()).isZero();
        }
    }
}
