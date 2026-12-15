package com.quzhijie.server.features.resources;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.util.Base64;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:tool-resources;MODE=MySQL;DB_CLOSE_DELAY=-1",
        "spring.datasource.username=sa",
        "spring.datasource.password="
})
class ToolResourcesTest {
    private static final String ADMIN = "/api/admin/resources";
    private static final String PUBLIC = "/api/resources";
    private static final String FILE_ID = "bd04124a-aab1-4f89-af74-faba45b6c65b";
    private static final String DRAFT = """
            {"name":"Demo tool","type":"SOFTWARE","category":"Development","description":"Local installer",
             "platforms":"Windows, Linux","installerFileId":"%s"}
            """.formatted(FILE_ID);

    @Autowired JdbcTemplate jdbc;
    @Autowired WebApplicationContext context;
    MockMvc mvc;

    @BeforeEach
    void setup() {
        jdbc.execute("DROP TABLE IF EXISTS tool_resource_tags");
        jdbc.execute("DROP TABLE IF EXISTS tool_resource_icons");
        jdbc.execute("DROP TABLE IF EXISTS tool_resources");
        jdbc.execute("DROP TABLE IF EXISTS file_icons");
        jdbc.execute("DROP TABLE IF EXISTS stored_files");
        jdbc.execute("""
                CREATE TABLE stored_files (
                    id CHAR(36) PRIMARY KEY, folder_id CHAR(36), original_name VARCHAR(255), storage_key CHAR(36),
                    content_type VARCHAR(100), size_bytes BIGINT, sha256 CHAR(64), purpose VARCHAR(32),
                    visibility VARCHAR(12), state VARCHAR(12), created_at DATETIME(3), updated_at DATETIME(3)
                )
                """);
        jdbc.execute("""
                CREATE TABLE tool_resources (
                    id CHAR(36) PRIMARY KEY, name VARCHAR(120) NOT NULL, type VARCHAR(12) NOT NULL,
                    category VARCHAR(80) NOT NULL, description VARCHAR(500) NOT NULL, platforms VARCHAR(255) NOT NULL,
                    website_url VARCHAR(1024), download_url VARCHAR(1024),
                    installer_file_id CHAR(36) REFERENCES stored_files(id) ON DELETE SET NULL,
                    visible BOOLEAN NOT NULL DEFAULT FALSE, version VARCHAR(80)
                )
                """);
        jdbc.execute("""
                CREATE TABLE tool_resource_tags (
                    resource_id CHAR(36) REFERENCES tool_resources(id) ON DELETE CASCADE,
                    name VARCHAR(80) NOT NULL, PRIMARY KEY (resource_id, name))
                """);
        jdbc.execute("""
                CREATE TABLE file_icons (
                    file_id CHAR(36) PRIMARY KEY REFERENCES stored_files(id) ON DELETE CASCADE, png BLOB
                )
                """);
        jdbc.execute("""
                CREATE TABLE tool_resource_icons (
                    resource_id CHAR(36) PRIMARY KEY REFERENCES tool_resources(id) ON DELETE CASCADE, png BLOB NOT NULL
                )
                """);
        jdbc.update("""
                INSERT INTO stored_files (id, original_name, size_bytes, purpose, visibility, state)
                VALUES (?, 'setup.zip', 12, 'GENERAL', 'PRIVATE', 'ACTIVE')
                """, FILE_ID);
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
    }

    @Test
    void publishesVersionsAndChangesVisibilityForAllToolsWithoutPublishingTheirFiles() throws Exception {
        var admin = user("resource-test").roles("ADMIN");
        String withVersion = DRAFT.replace("\"name\"", "\"version\":\" 1.0-beta \",\"name\"");
        String id = JsonPath.read(mvc.perform(post(ADMIN).with(admin)
                        .contentType(MediaType.APPLICATION_JSON).content(withVersion))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.version").value("1.0-beta"))
                .andReturn().getResponse().getContentAsString(), "$.id");
        mvc.perform(post(ADMIN).with(admin).contentType(MediaType.APPLICATION_JSON)
                        .content(DRAFT.replace("Demo tool", "Second tool")))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.version").doesNotExist());
        mvc.perform(patch(ADMIN + "/visibility").with(admin).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"visible\":true}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.affected").value(2));
        mvc.perform(get(PUBLIC)).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].version").value("1.0-beta"))
                .andExpect(jsonPath("$[0].installerFileId").doesNotExist());
        mvc.perform(put(ADMIN + "/" + id).with(admin).contentType(MediaType.APPLICATION_JSON)
                        .content(DRAFT.replace("\"name\"", "\"version\":\"\",\"name\"")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.version").doesNotExist());
        mvc.perform(patch(ADMIN + "/visibility").with(admin).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"visible\":false}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.affected").value(2));
        mvc.perform(get(PUBLIC)).andExpect(status().isOk()).andExpect(jsonPath("$").isEmpty());
    }

    @Test
    void separatesCatalogVisibilityFromInstallerVisibilityAndKeepsTheCardAfterDeletion() throws Exception {
        var admin = user("resource-test").roles("ADMIN");
        mvc.perform(get(ADMIN)).andExpect(status().isUnauthorized());
        mvc.perform(get(ADMIN).with(user("reader").roles("USER"))).andExpect(status().isForbidden());
        String created = mvc.perform(post(ADMIN).with(admin).contentType(MediaType.APPLICATION_JSON).content(DRAFT))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.visible").value(false))
                .andExpect(jsonPath("$.installer.visibility").value("PRIVATE"))
                .andReturn().getResponse().getContentAsString();
        String id = JsonPath.read(created, "$.id");
        mvc.perform(get(PUBLIC)).andExpect(status().isOk()).andExpect(jsonPath("$").isEmpty());
        mvc.perform(patch(ADMIN + "/" + id + "/visibility").with(admin)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"visible\":true}"))
                .andExpect(status().isOk());
        mvc.perform(get(PUBLIC)).andExpect(jsonPath("$[0].name").value("Demo tool"))
                .andExpect(jsonPath("$[0].installerFileId").doesNotExist());
        jdbc.update("UPDATE stored_files SET visibility = 'PUBLIC' WHERE id = ?", FILE_ID);
        mvc.perform(get(PUBLIC)).andExpect(jsonPath("$[0].installerFileId").value(FILE_ID))
                .andExpect(jsonPath("$[0].installer").doesNotExist());
        jdbc.update("UPDATE stored_files SET visibility = 'PRIVATE' WHERE id = ?", FILE_ID);
        mvc.perform(get(PUBLIC)).andExpect(jsonPath("$[0].installerFileId").doesNotExist());
        jdbc.update("DELETE FROM stored_files WHERE id = ?", FILE_ID);
        mvc.perform(get(PUBLIC)).andExpect(jsonPath("$[0].name").value("Demo tool"));
        mvc.perform(put(ADMIN + "/" + id).with(admin).contentType(MediaType.APPLICATION_JSON)
                        .content(DRAFT.replace("Demo tool", "Updated").replace("\"" + FILE_ID + "\"", "null")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.visible").value(true));
        mvc.perform(get(PUBLIC)).andExpect(jsonPath("$[0].name").value("Updated"));
    }

    @Test
    void resolvesPublicInstallerIconsAndPersistsManualOverrides() throws Exception {
        var admin = user("resource-test").roles("ADMIN");
        byte[] automatic = png(64, 0xffff6000);
        jdbc.update("UPDATE stored_files SET original_name = 'setup.EXE' WHERE id = ?", FILE_ID);
        jdbc.update("INSERT INTO file_icons (file_id, png) VALUES (?, ?)", FILE_ID, automatic);
        String id = JsonPath.read(mvc.perform(post(ADMIN).with(admin)
                        .contentType(MediaType.APPLICATION_JSON).content(DRAFT))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString(), "$.id");
        String icon = PUBLIC + "/" + id + "/icon";
        show(id, true);
        mvc.perform(get(icon)).andExpect(status().isNotFound());
        jdbc.update("UPDATE stored_files SET visibility = 'PUBLIC' WHERE id = ?", FILE_ID);
        mvc.perform(get(icon)).andExpect(status().isOk()).andExpect(content().bytes(automatic));
        mvc.perform(get(PUBLIC)).andExpect(status().isOk()).andExpect(jsonPath("$[0].iconUrl").value(icon));

        String encoded = Base64.getEncoder().encodeToString(png(12, 0xff007700));
        mvc.perform(put(ADMIN + "/" + id).with(admin).contentType(MediaType.APPLICATION_JSON)
                        .content(withIcon(DRAFT, encoded)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.hasCustomIcon").value(true));
        jdbc.update("UPDATE stored_files SET visibility = 'PRIVATE' WHERE id = ?", FILE_ID);
        byte[] manual = mvc.perform(get(icon)).andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.IMAGE_PNG))
                .andReturn().getResponse().getContentAsByteArray();
        var image = ImageIO.read(new ByteArrayInputStream(manual));
        assertThat(image.getWidth()).isEqualTo(64);
        assertThat(image.getHeight()).isEqualTo(64);
        assertThat(image.getRGB(31, 31)).isEqualTo(0xff007700);
        mvc.perform(put(ADMIN + "/" + id).with(admin).contentType(MediaType.APPLICATION_JSON).content(DRAFT))
                .andExpect(status().isOk()).andExpect(jsonPath("$.hasCustomIcon").value(true));

        show(id, false);
        mvc.perform(get(icon)).andExpect(status().isNotFound());
        mvc.perform(get(ADMIN + "/" + id + "/icon")).andExpect(status().isUnauthorized());
        mvc.perform(get(ADMIN + "/" + id + "/icon").with(admin)).andExpect(status().isOk())
                .andExpect(content().bytes(manual));
        show(id, true);
        jdbc.update("UPDATE stored_files SET visibility = 'PUBLIC' WHERE id = ?", FILE_ID);
        mvc.perform(put(ADMIN + "/" + id).with(admin).contentType(MediaType.APPLICATION_JSON)
                        .content(withIcon(DRAFT, "")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.hasCustomIcon").value(false));
        mvc.perform(get(icon)).andExpect(status().isOk()).andExpect(content().bytes(automatic));
    }

    @Test
    void savesAWebIconOnCreateAndRollsBackInvalidImages() throws Exception {
        var admin = user("resource-test").roles("ADMIN");
        String web = """
                {"name":"Documentation","type":"WEB","category":"Development","description":"Docs",
                 "websiteUrl":"https://example.com/"}
                """;
        mvc.perform(post(ADMIN).with(admin).contentType(MediaType.APPLICATION_JSON).content(withIcon(web, "bm90LWltYWdl")))
                .andExpect(status().isBadRequest());
        mvc.perform(get(ADMIN).with(admin)).andExpect(status().isOk()).andExpect(jsonPath("$").isEmpty());
        String encoded = Base64.getEncoder().encodeToString(png(10, 0xff1100ff));
        String id = JsonPath.read(mvc.perform(post(ADMIN).with(admin).contentType(MediaType.APPLICATION_JSON)
                        .content(withIcon(web, encoded)))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.hasCustomIcon").value(true))
                .andReturn().getResponse().getContentAsString(), "$.id");
        show(id, true);
        mvc.perform(get(PUBLIC)).andExpect(status().isOk()).andExpect(jsonPath("$[0].type").value("WEB"))
                .andExpect(jsonPath("$[0].iconUrl").value(PUBLIC + "/" + id + "/icon"));
        mvc.perform(get(PUBLIC + "/" + id + "/icon")).andExpect(status().isOk());
    }

    @Test
    void adminCanSeeHiddenEntryIconsAndDeleteTheEntryWithoutDeletingItsInstaller() throws Exception {
        var admin = user("resource-test").roles("ADMIN");
        byte[] automatic = png(64, 0xffff6000);
        jdbc.update("UPDATE stored_files SET original_name = 'setup.exe', visibility = 'PUBLIC' WHERE id = ?", FILE_ID);
        jdbc.update("INSERT INTO file_icons (file_id, png) VALUES (?, ?)", FILE_ID, automatic);
        String id = JsonPath.read(mvc.perform(post(ADMIN).with(admin)
                        .contentType(MediaType.APPLICATION_JSON).content(DRAFT))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString(), "$.id");
        String adminIcon = ADMIN + "/" + id + "/icon";
        mvc.perform(get(adminIcon).with(admin)).andExpect(status().isOk()).andExpect(content().bytes(automatic));
        mvc.perform(get(PUBLIC + "/" + id + "/icon")).andExpect(status().isNotFound());

        jdbc.update("UPDATE stored_files SET visibility = 'PRIVATE' WHERE id = ?", FILE_ID);
        mvc.perform(get(adminIcon).with(admin)).andExpect(status().isNotFound());
        byte[] imported = mvc.perform(get("/api/admin/files/" + FILE_ID + "/icon").with(admin))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsByteArray();
        mvc.perform(put(ADMIN + "/" + id).with(admin).contentType(MediaType.APPLICATION_JSON)
                        .content(withIcon(DRAFT, Base64.getEncoder().encodeToString(imported))))
                .andExpect(status().isOk()).andExpect(jsonPath("$.hasCustomIcon").value(true));
        mvc.perform(get(adminIcon).with(admin)).andExpect(status().isOk());
        show(id, true);
        mvc.perform(get(PUBLIC + "/" + id + "/icon")).andExpect(status().isOk());
        mvc.perform(delete(ADMIN + "/" + id)).andExpect(status().isUnauthorized());
        mvc.perform(delete(ADMIN + "/" + id).with(user("reader").roles("USER")))
                .andExpect(status().isForbidden());
        mvc.perform(delete(ADMIN + "/" + id).with(admin)).andExpect(status().isNoContent());
        mvc.perform(delete(ADMIN + "/" + id).with(admin)).andExpect(status().isNoContent());
        mvc.perform(get(PUBLIC)).andExpect(status().isOk()).andExpect(jsonPath("$").isEmpty());
        mvc.perform(get(PUBLIC + "/" + id + "/icon")).andExpect(status().isNotFound());
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM tool_resource_icons WHERE resource_id = ?", Integer.class, id))
                .isZero();
        assertThat(jdbc.queryForObject("SELECT visibility FROM stored_files WHERE id = ?", String.class, FILE_ID))
                .isEqualTo("PRIVATE");
        mvc.perform(get("/api/admin/files/" + FILE_ID + "/icon").with(admin))
                .andExpect(status().isOk()).andExpect(content().bytes(automatic));
    }

    @Test
    void publishesOnlyRequestedToolsAndDeduplicatesTheirSharedInstaller() throws Exception {
        var admin = user("writer").roles("ADMIN");
        String first = createTool(DRAFT);
        String second = createTool(DRAFT.replace("Demo tool", "Second"));
        String outside = createTool(DRAFT.replace("Demo tool", "Outside").replace("\"" + FILE_ID + "\"", "null"));
        String targets = """
                {"items":[{"id":"%s","installerFileId":"%s"},{"id":"%s","installerFileId":"%s"}]}
                """.formatted(first, FILE_ID, second, FILE_ID);
        String publish = ADMIN + "/publish";
        mvc.perform(post(publish).contentType(MediaType.APPLICATION_JSON).content(targets))
                .andExpect(status().isUnauthorized());
        mvc.perform(post(publish).with(user("reader").roles("USER")).contentType(MediaType.APPLICATION_JSON).content(targets))
                .andExpect(status().isForbidden());
        mvc.perform(post(publish).with(admin).contentType(MediaType.APPLICATION_JSON).content("{\"items\":[]}"))
                .andExpect(status().isBadRequest());
        mvc.perform(post(publish).with(admin).contentType(MediaType.APPLICATION_JSON)
                        .content(targets.replace(second, outside)))
                .andExpect(status().isConflict());
        mvc.perform(get(PUBLIC)).andExpect(jsonPath("$").isEmpty());
        assertThat(jdbc.queryForObject("SELECT visibility FROM stored_files WHERE id = ?", String.class, FILE_ID))
                .isEqualTo("PRIVATE");
        mvc.perform(post(publish).with(admin).contentType(MediaType.APPLICATION_JSON).content(targets))
                .andExpect(status().isOk()).andExpect(jsonPath("$.entriesShown").value(2))
                .andExpect(jsonPath("$.filesPublished").value(1));
        mvc.perform(get(PUBLIC)).andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].installerFileId").value(FILE_ID));
        mvc.perform(post(publish).with(admin).contentType(MediaType.APPLICATION_JSON).content(targets))
                .andExpect(status().isOk()).andExpect(jsonPath("$.entriesShown").value(0))
                .andExpect(jsonPath("$.filesPublished").value(0));
        assertThat(jdbc.queryForObject("SELECT visible FROM tool_resources WHERE id = ?", Boolean.class, outside)).isFalse();
    }

    @Test
    void tagsFollowTheEntryAcrossEditsPublicationAndDeletion() throws Exception {
        var admin = user("writer").roles("ADMIN");
        String tagged = DRAFT.replace("\"name\":", "\"tags\":[\" SQL \",\"sql\",\"工具\"],\"name\":");
        String id = createTool(tagged);
        mvc.perform(get(ADMIN).with(admin)).andExpect(jsonPath("$[0].tags.length()").value(2));
        mvc.perform(get(PUBLIC)).andExpect(jsonPath("$").isEmpty());
        show(id, true);
        mvc.perform(put(ADMIN + "/" + id).with(admin).contentType(MediaType.APPLICATION_JSON).content(DRAFT))
                .andExpect(jsonPath("$.tags.length()").value(2));
        mvc.perform(get(PUBLIC)).andExpect(jsonPath("$[0].tags").value(
                org.hamcrest.Matchers.containsInAnyOrder("SQL", "工具")));
        mvc.perform(put(ADMIN + "/" + id).with(admin).contentType(MediaType.APPLICATION_JSON)
                        .content(DRAFT.replace("\"name\":", "\"tags\":[],\"name\":")))
                .andExpect(jsonPath("$.tags").isEmpty());
        mvc.perform(put(ADMIN + "/" + id).with(admin).contentType(MediaType.APPLICATION_JSON).content(tagged))
                .andExpect(status().isOk());
        mvc.perform(delete(ADMIN + "/" + id).with(admin)).andExpect(status().isNoContent());
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM tool_resource_tags", Integer.class)).isZero();
    }

    private String createTool(String body) throws Exception {
        return JsonPath.read(mvc.perform(post(ADMIN).with(user("writer").roles("ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString(), "$.id");
    }

    private void show(String id, boolean visible) throws Exception {
        mvc.perform(patch(ADMIN + "/" + id + "/visibility").with(user("resource-test").roles("ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"visible\":" + visible + "}"))
                .andExpect(status().isOk());
    }

    private static byte[] png(int size, int color) throws Exception {
        var image = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < size; y++) for (int x = 0; x < size; x++) image.setRGB(x, y, color);
        var out = new ByteArrayOutputStream();
        ImageIO.write(image, "png", out);
        return out.toByteArray();
    }

    private static String withIcon(String body, String encoded) {
        return body.strip().replaceFirst("}$", ",\"iconData\":\"" + encoded + "\"}");
    }

    @Test
    void validatesLinksAndInstallerPurpose() throws Exception {
        var admin = user("resource-test").roles("ADMIN");
        mvc.perform(post(ADMIN).with(admin).contentType(MediaType.APPLICATION_JSON)
                        .content(DRAFT.replace("\"installerFileId\"", "\"websiteUrl\":\"javascript:alert(1)\",\"installerFileId\"")))
                .andExpect(status().isBadRequest());
        jdbc.update("UPDATE stored_files SET purpose = 'ARTICLE_IMAGE' WHERE id = ?", FILE_ID);
        mvc.perform(post(ADMIN).with(admin).contentType(MediaType.APPLICATION_JSON).content(DRAFT))
                .andExpect(status().isConflict());
    }
}
