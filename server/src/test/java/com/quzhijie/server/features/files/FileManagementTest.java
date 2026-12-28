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
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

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
    static Path testStorage;
    static Path storage;
    static Path diaryStorage;
    static Path healthStorage;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private WebApplicationContext context;

    private MockMvc mvc;

    @DynamicPropertySource
    static void storageRoot(DynamicPropertyRegistry registry) {
        storage = testStorage.resolve("files");
        diaryStorage = testStorage.resolve("diary-images");
        healthStorage = testStorage.resolve("health-medicines");
        registry.add("app.storage.root", () -> storage.toString());
        registry.add("app.storage.diary-root", () -> diaryStorage.toString());
        registry.add("app.storage.health-root", () -> healthStorage.toString());
    }

    @BeforeEach
    void resetData() throws Exception {
        jdbc.execute("DROP TABLE IF EXISTS health_medicines");
        jdbc.execute("DROP TABLE IF EXISTS file_icons");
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
        jdbc.execute("""
                CREATE TABLE file_icons (
                    file_id CHAR(36) PRIMARY KEY REFERENCES stored_files(id) ON DELETE CASCADE, png BLOB
                )
                """);
        jdbc.execute("""
                CREATE TABLE health_medicines (
                    id CHAR(36) PRIMARY KEY, name VARCHAR(200) NOT NULL, specification VARCHAR(160),
                    manufacturer VARCHAR(200), default_dosage VARCHAR(120), default_frequency VARCHAR(120), notes TEXT,
                    active BOOLEAN NOT NULL, image_file_id CHAR(36) REFERENCES stored_files(id),
                    leaflet_file_id CHAR(36) REFERENCES stored_files(id), revision INT NOT NULL
                )
                """);
        for (Path root : List.of(storage, diaryStorage, healthStorage)) {
            Files.createDirectories(root);
            try (var objects = Files.list(root)) {
                for (Path object : objects.toList()) Files.delete(object);
            }
        }
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
    }

    @Test
    @org.springframework.test.context.jdbc.Sql("/diary-notes.sql")
    void medicineAttachmentsArePrivateAndUseTheirOwnStorage() throws Exception {
        var admin = user("writer").roles("ADMIN");
        String id = "99999999-9999-9999-9999-999999999999";
        String base = "/api/admin/health/medicines/" + id;
        String publicImage = "/api/health/medicines/" + id + "/attachments/image";
        String publicLeaflet = "/api/health/medicines/" + id + "/attachments/leaflet";
        mvc.perform(put(base).with(admin).contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"Fixture medicine\",\"active\":true,\"revision\":0}"))
                .andExpect(status().isOk());
        var png = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(4, 4, BufferedImage.TYPE_INT_RGB), "png", png);
        byte[] image = png.toByteArray();
        byte[] pdf = "%PDF-1.4\n%%EOF\n".getBytes(StandardCharsets.US_ASCII);
        mvc.perform(multipart(base + "/attachments/image").file(new MockMultipartFile("file", "fake.png", "image/png", pdf))
                .param("revision", "1").with(admin)).andExpect(status().isUnsupportedMediaType());
        var imageResponse = mvc.perform(multipart(base + "/attachments/image")
                .file(new MockMultipartFile("file", "medicine.png", "image/png", image))
                .param("revision", "1").with(admin)).andExpect(status().isOk())
                .andExpect(jsonPath("$.image.name").value("medicine.png")).andExpect(jsonPath("$.revision").value(2)).andReturn();
        String imageId = JsonPath.read(imageResponse.getResponse().getContentAsString(), "$.image.id");
        String storageKey = jdbc.queryForObject("SELECT storage_key FROM stored_files WHERE id=?", String.class, imageId);
        assertThat(healthStorage.resolve(storageKey)).exists();
        assertThat(storage.resolve(storageKey)).doesNotExist();
        mvc.perform(get(FILES).with(admin)).andExpect(status().isOk()).andExpect(jsonPath("$.total").value(0));
        mvc.perform(patch(FILES + "/" + imageId + "/visibility").with(admin).contentType(MediaType.APPLICATION_JSON)
                .content("{\"visibility\":\"PUBLIC\"}")).andExpect(status().isConflict());
        mvc.perform(delete(FILES + "/" + imageId).with(admin)).andExpect(status().isConflict());
        mvc.perform(get("/api/files/" + imageId + "/preview")).andExpect(status().isNotFound());
        mvc.perform(get(publicImage)).andExpect(status().isUnauthorized());
        mvc.perform(head(publicImage)).andExpect(status().isUnauthorized());

        mvc.perform(post("/api/admin/passcodes/health").with(admin).contentType(MediaType.APPLICATION_JSON)
                .content("{\"label\":\"Fixture\",\"passcode\":\"attachment-fixture\"}")).andExpect(status().isNoContent());
        var healthCookie = mvc.perform(post("/api/health/unlock").contentType(MediaType.APPLICATION_JSON)
                .content("{\"passcode\":\"attachment-fixture\"}")).andExpect(status().isNoContent())
                .andReturn().getResponse().getCookie("blog_health_access");
        mvc.perform(get(publicImage).cookie(healthCookie)).andExpect(status().isOk())
                .andExpect(content().contentType("image/png")).andExpect(content().bytes(image));
        mvc.perform(multipart(base + "/attachments/leaflet").file(new MockMultipartFile("file", "bad.pdf", "application/pdf", new byte[]{1, 2, 3}))
                .param("revision", "2").with(admin)).andExpect(status().isUnsupportedMediaType());
        var leafletResponse = mvc.perform(multipart(base + "/attachments/leaflet")
                .file(new MockMultipartFile("file", "instructions.pdf", "application/pdf", pdf))
                .param("revision", "2").with(admin)).andExpect(status().isOk())
                .andExpect(jsonPath("$.leaflet.contentType").value("application/pdf")).andExpect(jsonPath("$.revision").value(3)).andReturn();
        String leafletId = JsonPath.read(leafletResponse.getResponse().getContentAsString(), "$.leaflet.id");
        String leafletKey = jdbc.queryForObject("SELECT storage_key FROM stored_files WHERE id=?", String.class, leafletId);
        mvc.perform(get(publicLeaflet)).andExpect(status().isUnauthorized());
        mvc.perform(get(publicLeaflet).cookie(healthCookie)).andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION, containsString("attachment")))
                .andExpect(content().bytes(pdf));
        mvc.perform(delete(base + "/attachments/leaflet").param("revision", "2").with(admin))
                .andExpect(status().isConflict());
        mvc.perform(delete(base + "/attachments/leaflet").param("revision", "3").with(admin))
                .andExpect(status().isOk()).andExpect(jsonPath("$.leaflet").isEmpty());
        mvc.perform(get(publicLeaflet).cookie(healthCookie)).andExpect(status().isNotFound());
        assertThat(healthStorage.resolve(leafletKey)).doesNotExist();
    }

    @Test
    void renamesAndMovesAFolderWhilePreservingDescendantsAndPublicFileLinks() throws Exception {
        var admin = user("admin").roles("ADMIN");
        String originalParent = createFolder(null, "原目录");
        String target = createFolder(null, "目标目录");
        String folder = createFolder(originalParent, "安装包");
        String leaf = createFolder(folder, "Windows");
        byte[] contents = "sample archive".getBytes(StandardCharsets.UTF_8);
        String file = id(mvc.perform(multipart(FILES)
                        .file(new MockMultipartFile("file", "setup.zip", null, contents))
                        .param("folderId", leaf).with(admin))
                .andExpect(status().isCreated()).andReturn());
        visibility(file, "PUBLIC");
        String download = "/api/files/" + file + "/download";

        mvc.perform(patch(FOLDERS + "/" + folder + "/name").with(admin)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"软件安装包\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.name").value("软件安装包"));
        mvc.perform(patch(FOLDERS + "/" + folder + "/parent").with(admin)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"parentId\":\"%s\"}".formatted(target)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.parentId").value(target));
        mvc.perform(get(FOLDERS).with(admin).param("parentId", originalParent))
                .andExpect(status().isOk()).andExpect(jsonPath("$").isEmpty());
        mvc.perform(get(FOLDERS + "/" + leaf + "/path").with(admin))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].id").value(target))
                .andExpect(jsonPath("$[1].name").value("软件安装包"))
                .andExpect(jsonPath("$[2].id").value(leaf));
        mvc.perform(get(download)).andExpect(status().isOk()).andExpect(content().bytes(contents));

        mvc.perform(patch(FOLDERS + "/" + folder + "/parent").with(admin)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"parentId\":null}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.parentId").doesNotExist());
        mvc.perform(get(FOLDERS + "/" + leaf + "/path").with(admin))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].id").value(folder))
                .andExpect(jsonPath("$[1].id").value(leaf));
    }

    @Test
    void rejectsMovingIntoItselfOrDescendantsAndDeletingNonEmptyFolders() throws Exception {
        var admin = user("admin").roles("ADMIN");
        String parent = createFolder(null, "资料");
        String child = createFolder(parent, "子目录");
        for (String invalidTarget : List.of(parent, child)) {
            mvc.perform(patch(FOLDERS + "/" + parent + "/parent").with(admin)
                            .contentType(MediaType.APPLICATION_JSON).content("{\"parentId\":\"%s\"}".formatted(invalidTarget)))
                    .andExpect(status().isConflict());
        }
        mvc.perform(delete(FOLDERS + "/" + parent).with(admin)).andExpect(status().isConflict());
        jdbc.update("""
                INSERT INTO stored_files (id, folder_id, original_name, storage_key, content_type, size_bytes, purpose, visibility, state)
                VALUES (?, ?, 'pending.zip', ?, 'application/octet-stream', 0, 'SOFTWARE', 'PRIVATE', 'UPLOADING')
                """, UUID.randomUUID().toString(), child, UUID.randomUUID().toString());
        mvc.perform(delete(FOLDERS + "/" + child).with(admin)).andExpect(status().isConflict());
        mvc.perform(get(FOLDERS + "/" + child + "/path")).andExpect(status().isUnauthorized());
        mvc.perform(delete(FOLDERS + "/" + child).with(user("reader").roles("USER")))
                .andExpect(status().isForbidden());
        String empty = createFolder(parent, "空目录");
        mvc.perform(delete(FOLDERS + "/" + empty).with(admin)).andExpect(status().isNoContent());
        mvc.perform(delete(FOLDERS + "/" + empty).with(admin)).andExpect(status().isNoContent());
        mvc.perform(get(FOLDERS + "/" + empty + "/path").with(admin)).andExpect(status().isNotFound());
    }

    @Test
    void concurrentOpposingMovesCannotCreateACycle() throws Exception {
        String first = createFolder(null, "目录 A");
        String second = createFolder(null, "目录 B");
        var start = new CountDownLatch(1);
        var executor = Executors.newFixedThreadPool(2);
        try {
            var forward = executor.submit(moveAfter(start, first, second));
            var backward = executor.submit(moveAfter(start, second, first));
            start.countDown();
            assertThat(List.of(forward.get(10, TimeUnit.SECONDS), backward.get(10, TimeUnit.SECONDS)))
                    .containsExactlyInAnyOrder(200, 409);
        } finally {
            executor.shutdownNow();
        }
    }

    private Callable<Integer> moveAfter(CountDownLatch start, String folder, String target) {
        return () -> {
            start.await();
            return mvc.perform(patch(FOLDERS + "/" + folder + "/parent").with(user("admin").roles("ADMIN"))
                            .contentType(MediaType.APPLICATION_JSON).content("{\"parentId\":\"%s\"}".formatted(target)))
                    .andReturn().getResponse().getStatus();
        };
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

    @Test
    @org.springframework.test.context.jdbc.Sql("/diary-notes.sql")
    void diaryImageFollowsItsPublishedEntryAndCurrentReferences() throws Exception {
        jdbc.execute("""
                CREATE TABLE IF NOT EXISTS diary_entries (
                    entry_date DATE PRIMARY KEY, title VARCHAR(120), body MEDIUMTEXT,
                    status VARCHAR(12), revision INT)
                """);
        var admin = user("writer").roles("ADMIN");
        mvc.perform(post("/api/admin/diary-passcodes").with(admin).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"label\":\"Image test\",\"passcode\":\"image-fixture-123\"}"))
                .andExpect(status().isNoContent());
        var reader = mvc.perform(post("/api/diary/unlock").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"passcode\":\"image-fixture-123\"}"))
                .andExpect(status().isNoContent()).andReturn().getResponse().getCookie("blog_diary_access");
        String date = "2035-04-16";
        String diary = "/api/admin/diary/" + date;
        var out = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(2, 1, BufferedImage.TYPE_INT_RGB), "gif", out);
        var gif = new MockMultipartFile("file", "sticker.gif", "image/gif", out.toByteArray());
        String image = id(mvc.perform(multipart(FILES).file(gif).param("purpose", "DIARY_IMAGE").with(admin))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.visibility").value("PRIVATE")).andReturn());
        String storageKey = jdbc.queryForObject("SELECT storage_key FROM stored_files WHERE id = ?", String.class, image);
        assertThat(diaryStorage.resolve(storageKey)).exists();
        assertThat(storage.resolve(storageKey)).doesNotExist();
        mvc.perform(get(FILES).with(admin)).andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(0));
        mvc.perform(get(FILES).param("q", "sticker.gif").with(admin)).andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(0));
        mvc.perform(get(FILES + "/" + image + "/preview").with(admin)).andExpect(status().isOk())
                .andExpect(content().bytes(out.toByteArray()));
        String folder = createFolder(null, "个人目录");
        mvc.perform(patch(FILES + "/" + image + "/folder").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"folderId\":\"%s\"}".formatted(folder)).with(admin))
                .andExpect(status().isConflict());
        mvc.perform(multipart(FILES).file(gif).param("purpose", "DIARY_IMAGE").param("folderId", folder).with(admin))
                .andExpect(status().isBadRequest());
        String path = "/api/diary/" + date + "/images/" + image;
        String draft = """
                {"title":"Diary","body":"Hi 😊![](diary-sticker:%s)","revision":0}
                """.formatted(image);
        mvc.perform(put(diary).with(admin).contentType(MediaType.APPLICATION_JSON).content(draft))
                .andExpect(status().isOk());
        mvc.perform(get(path).cookie(reader)).andExpect(status().isNotFound());
        mvc.perform(post(diary + "/publish?revision=1").with(admin)).andExpect(status().isOk());
        mvc.perform(get(path)).andExpect(status().isUnauthorized());
        mvc.perform(head(path)).andExpect(status().isUnauthorized());
        mvc.perform(get(path).cookie(reader)).andExpect(status().isOk()).andExpect(content().bytes(out.toByteArray()))
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, containsString("no-store")));
        // An older image in the ordinary root remains readable, but stays out of its list.
        Files.move(diaryStorage.resolve(storageKey), storage.resolve(storageKey));
        mvc.perform(get(path).cookie(reader)).andExpect(status().isOk()).andExpect(content().bytes(out.toByteArray()));
        mvc.perform(get(FILES).with(admin)).andExpect(jsonPath("$.total").value(0));
        Files.copy(storage.resolve(storageKey), diaryStorage.resolve(storageKey));
        mvc.perform(get(path).cookie(reader)).andExpect(status().isOk()).andExpect(content().bytes(out.toByteArray()));
        mvc.perform(head(path).cookie(reader)).andExpect(status().isOk());
        mvc.perform(get("/api/files/" + image + "/preview")).andExpect(status().isNotFound());
        mvc.perform(patch(FILES + "/" + image + "/visibility").with(admin)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"visibility\":\"PUBLIC\"}"))
                .andExpect(status().isConflict());
        mvc.perform(get("/api/diary/" + date + "/images/" + UUID.randomUUID()).cookie(reader)).andExpect(status().isNotFound());
        mvc.perform(post(diary + "/unpublish?revision=2").with(admin)).andExpect(status().isOk());
        mvc.perform(get(path).cookie(reader)).andExpect(status().isNotFound());
        mvc.perform(put(diary).with(admin).contentType(MediaType.APPLICATION_JSON)
                        .content(draft.replace(image, UUID.randomUUID().toString()).replace("\"revision\":0", "\"revision\":3")))
                .andExpect(status().isUnprocessableContent());
        mvc.perform(put(diary).with(admin).contentType(MediaType.APPLICATION_JSON)
                        .content(draft.replace("\"revision\":0", "\"revision\":3").replace("![](diary-sticker:", "removed (")))
                .andExpect(status().isOk());
        mvc.perform(post(diary + "/publish?revision=4").with(admin)).andExpect(status().isOk());
        mvc.perform(get(path).cookie(reader)).andExpect(status().isNotFound());
        String note = diary + "/notes/" + "f".repeat(32);
        String shortDraft = """
                {"body":"![海边](diary-photo:%s?style=polaroid)","revision":0,"publish":false}
                """.formatted(image);
        mvc.perform(put(note).with(admin).contentType(MediaType.APPLICATION_JSON).content(shortDraft))
                .andExpect(status().isOk());
        mvc.perform(get(path).cookie(reader)).andExpect(status().isNotFound());
        mvc.perform(put(note).with(admin).contentType(MediaType.APPLICATION_JSON)
                        .content(shortDraft.replace("\"revision\":0", "\"revision\":1").replace("\"publish\":false", "\"publish\":true")))
                .andExpect(status().isOk());
        mvc.perform(get(path).cookie(reader)).andExpect(status().isOk()).andExpect(content().bytes(out.toByteArray()));
        mvc.perform(post(note + "/unpublish?revision=2").with(admin)).andExpect(status().isOk());
        mvc.perform(head(path).cookie(reader)).andExpect(status().isNotFound());
        mvc.perform(delete(note + "?revision=3").with(admin)).andExpect(status().isOk())
                .andExpect(jsonPath("$.notes").isEmpty()).andExpect(jsonPath("$.status").value("published"));
        mvc.perform(get(path).cookie(reader)).andExpect(status().isNotFound());
        mvc.perform(get(FILES + "/" + image + "/preview").with(admin))
                .andExpect(status().isOk()).andExpect(content().bytes(out.toByteArray()));
        mvc.perform(delete(FILES + "/" + image).with(admin)).andExpect(status().isNoContent());
        assertThat(storage.resolve(storageKey)).doesNotExist();
        assertThat(diaryStorage.resolve(storageKey)).doesNotExist();
    }

    @Test
    void servesEmbeddedExeIconsForNewAndExistingFilesAndCleansTheCacheOnDelete() throws Exception {
        var admin = user("admin").roles("ADMIN");
        String file = id(mvc.perform(multipart(FILES)
                        .file(new MockMultipartFile("file", "setup.EXE", null, executableWithIcon())).with(admin))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.iconUrl").isString()).andReturn());
        String icon = FILES + "/" + file + "/icon";
        assertThat(jdbc.queryForObject("SELECT OCTET_LENGTH(png) FROM file_icons WHERE file_id = ?", Integer.class, file))
                .isPositive();
        mvc.perform(get(icon)).andExpect(status().isUnauthorized());
        mvc.perform(get(icon).with(user("reader").roles("USER"))).andExpect(status().isForbidden());
        jdbc.update("DELETE FROM file_icons WHERE file_id = ?", file);
        byte[] png = mvc.perform(get(icon).with(admin))
                .andExpect(status().isOk()).andExpect(content().contentType(MediaType.IMAGE_PNG))
                .andReturn().getResponse().getContentAsByteArray();
        var image = ImageIO.read(new java.io.ByteArrayInputStream(png));
        assertThat(image.getWidth()).isEqualTo(64);
        assertThat(image.getHeight()).isEqualTo(64);
        assertThat(image.getRGB(32, 32)).isEqualTo(0xff4000ff);
        String key = jdbc.queryForObject("SELECT storage_key FROM stored_files WHERE id = ?", String.class, file);
        Files.delete(storage.resolve(key));
        mvc.perform(get(icon).with(admin)).andExpect(status().isOk()).andExpect(content().bytes(png));
        mvc.perform(delete(FILES + "/" + file).with(admin)).andExpect(status().isNoContent());
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM file_icons", Integer.class)).isZero();
    }

    @Test
    void keepsMalformedExecutablesDownloadableAndCachesTheMissingIcon() throws Exception {
        var admin = user("admin").roles("ADMIN");
        byte[] invalid = { 'M', 'Z', 0, 0 };
        String file = id(mvc.perform(multipart(FILES)
                        .file(new MockMultipartFile("file", "broken.exe", null, invalid)).with(admin))
                .andExpect(status().isCreated()).andReturn());
        mvc.perform(get(FILES + "/" + file + "/icon").with(admin)).andExpect(status().isNotFound());
        mvc.perform(get(FILES + "/" + file + "/download").with(admin))
                .andExpect(status().isOk()).andExpect(content().bytes(invalid));
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM file_icons WHERE png IS NULL", Integer.class)).isEqualTo(1);
    }

    private byte[] executableWithIcon() {
        // A PE32+ container with one DIB icon resource and one group entry. There is no executable code.
        var pe = ByteBuffer.allocate(1024).order(ByteOrder.LITTLE_ENDIAN);
        pe.putShort(0, (short) 0x5a4d).putInt(0x3c, 0x40).putInt(0x40, 0x4550);
        pe.putShort(0x46, (short) 1).putShort(0x54, (short) 240);
        int optional = 0x58;
        pe.putShort(optional, (short) 0x20b).putInt(optional + 108, 16)
                .putInt(optional + 128, 0x1000).putInt(optional + 132, 512);
        int section = optional + 240;
        pe.putInt(section + 8, 512).putInt(section + 12, 0x1000)
                .putInt(section + 16, 512).putInt(section + 20, 512);
        var resources = pe.slice(512, 512).order(ByteOrder.LITTLE_ENDIAN);
        resources.putShort(14, (short) 2);
        resources.putInt(16, 3).putInt(20, 0x80000020);
        resources.putInt(24, 14).putInt(28, 0x80000060);
        iconResource(resources, 32, 7, 152, 192, 48);
        iconResource(resources, 96, 1, 168, 272, 20);
        resources.position(192);
        resources.putInt(40).putInt(1).putInt(2).putShort((short) 1).putShort((short) 32);
        resources.putInt(232, 0xff4000ff);
        resources.position(272);
        resources.putShort((short) 0).putShort((short) 1).putShort((short) 1)
                .put((byte) 1).put((byte) 1).putShort((short) 0)
                .putShort((short) 1).putShort((short) 32).putInt(48).putShort((short) 7);
        return pe.array();
    }

    private void iconResource(ByteBuffer resources, int offset, int id, int descriptor, int data, int length) {
        resources.putShort(offset + 14, (short) 1).putInt(offset + 16, id)
                .putInt(offset + 20, 0x80000000 | (offset + 24));
        resources.putShort(offset + 38, (short) 1).putInt(offset + 40, 1033).putInt(offset + 44, descriptor);
        resources.putInt(descriptor, 0x1000 + data).putInt(descriptor + 4, length);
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
