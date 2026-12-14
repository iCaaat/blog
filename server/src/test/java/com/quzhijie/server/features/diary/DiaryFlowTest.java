package com.quzhijie.server.features.diary;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:diary;MODE=MySQL;DB_CLOSE_DELAY=-1",
        "spring.datasource.username=sa", "spring.datasource.password="
})
@Transactional
class DiaryFlowTest {
    private static final String PUBLIC = "/api/diary/2026-12-14";
    private static final String ADMIN = "/api/admin/diary/2026-12-14";
    private static final String DRAFT = """
            {"title":"First","body":"private text","revision":0}
            """;
    private MockMvc mvc;

    @BeforeEach
    void setup(@Autowired WebApplicationContext context, @Autowired JdbcTemplate jdbc) {
        jdbc.execute("""
            CREATE TABLE IF NOT EXISTS diary_entries (
                entry_date DATE PRIMARY KEY, title VARCHAR(120) NOT NULL, body MEDIUMTEXT NOT NULL,
                status VARCHAR(12) NOT NULL, revision INT NOT NULL
            )
            """);
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
    }

    @Test
    void requiresAdminAndValidText() throws Exception {
        var guest = user("reader").roles("USER");
        mvc.perform(get("/api/admin/diary")).andExpect(status().isUnauthorized());
        mvc.perform(put(ADMIN).contentType(MediaType.APPLICATION_JSON).content(DRAFT)).andExpect(status().isUnauthorized());
        mvc.perform(get(ADMIN).with(guest)).andExpect(status().isForbidden());
        mvc.perform(put(ADMIN).with(guest).contentType(MediaType.APPLICATION_JSON).content(DRAFT)).andExpect(status().isForbidden());
        mvc.perform(post(ADMIN + "/publish?revision=1").with(guest)).andExpect(status().isForbidden());
        mvc.perform(post(ADMIN + "/unpublish?revision=2").with(guest)).andExpect(status().isForbidden());
        mvc.perform(put(ADMIN).with(user("admin").roles("ADMIN")).contentType(MediaType.APPLICATION_JSON)
                .content(DRAFT.replace("private text", "  "))).andExpect(status().isBadRequest());
    }

    @Test
    void privateUntilPublishedAndHiddenOnWithdrawal() throws Exception {
        var admin = user("writer").roles("ADMIN");
        mvc.perform(put(ADMIN).with(admin).contentType(MediaType.APPLICATION_JSON).content(DRAFT))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("draft"));
        mvc.perform(get(PUBLIC)).andExpect(status().isNotFound());
        mvc.perform(get("/api/diary")).andExpect(content().json("[]"));
        mvc.perform(get("/api/admin/diary").with(admin)).andExpect(jsonPath("$[0].status").value("draft"));
        mvc.perform(get(ADMIN).with(admin)).andExpect(jsonPath("$.body").value("private text"));
        mvc.perform(put(ADMIN).with(admin).contentType(MediaType.APPLICATION_JSON).content(DRAFT))
                .andExpect(status().isConflict());
        String edit = DRAFT.replace("private text", "revised").replace(":0", ":1");
        mvc.perform(put(ADMIN).with(admin).contentType(MediaType.APPLICATION_JSON).content(edit))
                .andExpect(status().isOk()).andExpect(jsonPath("$.revision").value(2));
        mvc.perform(post(ADMIN + "/publish?revision=1").with(admin)).andExpect(status().isConflict());
        mvc.perform(post(ADMIN + "/publish?revision=2").with(admin)).andExpect(status().isOk());
        mvc.perform(get(PUBLIC)).andExpect(jsonPath("$.body").value("revised")).andExpect(jsonPath("$.revision").doesNotExist());
        mvc.perform(get("/api/diary")).andExpect(jsonPath("$[0].date").value("2026-12-14"))
                .andExpect(jsonPath("$[0].body").doesNotExist());
        mvc.perform(put(ADMIN).with(admin).contentType(MediaType.APPLICATION_JSON).content(edit.replace(":1", ":3")))
                .andExpect(status().isConflict());
        mvc.perform(post(ADMIN + "/unpublish?revision=3").with(admin))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("draft"));
        mvc.perform(get(PUBLIC)).andExpect(status().isNotFound());
        mvc.perform(get("/api/diary")).andExpect(content().json("[]"));
    }
}
