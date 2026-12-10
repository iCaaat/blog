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
        jdbc.execute("DROP TABLE IF EXISTS tool_resources");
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
                    visible BOOLEAN NOT NULL DEFAULT FALSE
                )
                """);
        jdbc.update("""
                INSERT INTO stored_files (id, original_name, size_bytes, purpose, visibility, state)
                VALUES (?, 'setup.zip', 12, 'GENERAL', 'PRIVATE', 'ACTIVE')
                """, FILE_ID);
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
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
