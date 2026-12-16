package com.quzhijie.server.features.diary;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.jdbc.Sql;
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
@Sql("/diary-notes.sql")
class DiaryFlowTest {
    private static final String PUBLIC = "/api/diary/2026-12-14";
    private static final String ADMIN = "/api/admin/diary/2026-12-14";
    private static final String DRAFT = """
            {"title":"First","body":"private text","revision":0}
            """;
    private MockMvc mvc;

    @BeforeEach
    void setup(@Autowired WebApplicationContext context) {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
    }

    @Test
    void weatherIsPrivateVersionedAndRemovedWithTheLastNote(@Autowired JdbcTemplate jdbc) throws Exception {
        var admin = user("writer").roles("ADMIN");
        String path = ADMIN + "/weather";
        String first = ADMIN + "/notes/" + "b".repeat(32);
        String data = """
                {"city":"Shenzhen","latitude":22.54,"longitude":114.06,"description":"Cloudy",
                 "lowTemp":14,"highTemp":22.5,"weatherCode":3,"source":"forecast"}
                """.strip();
        mvc.perform(put(path).contentType(MediaType.APPLICATION_JSON).content(data)).andExpect(status().isUnauthorized());
        mvc.perform(delete(path + "?version=abc").with(user("reader").roles("USER"))).andExpect(status().isForbidden());
        mvc.perform(put(path).with(admin).contentType(MediaType.APPLICATION_JSON).content(data))
                .andExpect(status().isNotFound());
        mvc.perform(put(first).with(admin).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"body\":\"note\",\"revision\":0,\"publish\":true,\"weather\":" + data + "}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.weather.city").value("Shenzhen"));
        mvc.perform(get(PUBLIC)).andExpect(jsonPath("$.weather").doesNotHaveJsonPath())
                .andExpect(jsonPath("$.weatherEffect").value("cloud"))
                .andExpect(jsonPath("$.*").value(org.hamcrest.Matchers.hasSize(5)));
        mvc.perform(get("/api/diary")).andExpect(jsonPath("$[0].weather").doesNotHaveJsonPath())
                .andExpect(jsonPath("$[0].weatherEffect").doesNotHaveJsonPath());
        mvc.perform(put(path).with(admin).contentType(MediaType.APPLICATION_JSON).content(data))
                .andExpect(status().isConflict());
        mvc.perform(put(path).with(admin).contentType(MediaType.APPLICATION_JSON).content(data.replace("14,", "32,")))
                .andExpect(status().isBadRequest());
        String query = "SELECT version FROM diary_weather";
        String version = jdbc.queryForObject(query, String.class);
        String edit = data.replace("Cloudy", "Rain").replace("{", "{\"version\":\"" + version + "\",");
        mvc.perform(put(path).with(admin).contentType(MediaType.APPLICATION_JSON).content(edit))
                .andExpect(status().isOk());
        mvc.perform(get(ADMIN).with(admin)).andExpect(jsonPath("$.weather.description").value("Rain"))
                .andExpect(jsonPath("$.notes[0].revision").value(1));
        mvc.perform(delete(path + "?version=" + version).with(admin)).andExpect(status().isConflict());
        mvc.perform(delete(path + "?version=" + jdbc.queryForObject(query, String.class)).with(admin))
                .andExpect(status().isNoContent());
        mvc.perform(get(PUBLIC)).andExpect(jsonPath("$.weatherEffect").doesNotExist());
        mvc.perform(put(path).with(admin).contentType(MediaType.APPLICATION_JSON).content(data))
                .andExpect(status().isOk());
        mvc.perform(post(first + "/unpublish?revision=1").with(admin)).andExpect(status().isOk());
        mvc.perform(get(PUBLIC)).andExpect(status().isNotFound());
        mvc.perform(delete(first + "?revision=2").with(admin)).andExpect(status().isNoContent());
        org.assertj.core.api.Assertions.assertThat(jdbc.queryForList(query)).isEmpty();
    }

    @ParameterizedTest
    @CsvSource({",午后小雪,snow", ",随手记录,", "1,晴,sun", "48,雾,fog", "85,阵雪,snow", "95,雷雨,rain", "51,毛毛雨,rain"})
    void publicEffectsUseCodesOrManualDescriptions(Integer code, String text, String effect,
                                                   @Autowired JdbcTemplate jdbc) throws Exception {
        jdbc.update("INSERT INTO diary_entries VALUES ('2026-12-14','Day','Body','published',1)");
        jdbc.update("""
                INSERT INTO diary_weather VALUES ('2026-12-14','Private',22,114,?,?,1,2,'manual','1')
                """, text, code);
        mvc.perform(get(PUBLIC)).andExpect(jsonPath("$.weatherEffect").value(effect));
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
        mvc.perform(delete(ADMIN + "/notes/legacy?revision=1")).andExpect(status().isUnauthorized());
        mvc.perform(delete(ADMIN + "/notes/" + "a".repeat(32) + "?revision=1").with(guest))
                .andExpect(status().isForbidden());
        mvc.perform(put(ADMIN).with(user("admin").roles("ADMIN")).contentType(MediaType.APPLICATION_JSON)
                .content(DRAFT.replace("private text", "  "))).andExpect(status().isBadRequest());
    }

    @Test
    void deletingLegacyRequiresWithdrawalAndKeepsPublicNotesWithoutPrivateTitle() throws Exception {
        var admin = user("writer").roles("ADMIN");
        String legacy = ADMIN + "/notes/legacy";
        mvc.perform(put(ADMIN).with(admin).contentType(MediaType.APPLICATION_JSON).content(DRAFT))
                .andExpect(status().isOk());
        mvc.perform(put(ADMIN + "/notes/" + "a".repeat(32)).with(admin).contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"body":"public note","revision":0,"publish":true}
                        """)).andExpect(status().isOk());
        mvc.perform(post(ADMIN + "/publish?revision=1").with(admin)).andExpect(status().isOk());
        mvc.perform(delete(legacy + "?revision=2").with(admin)).andExpect(status().isConflict());
        mvc.perform(post(ADMIN + "/unpublish?revision=2").with(admin)).andExpect(status().isOk());
        mvc.perform(delete(legacy + "?revision=1").with(admin)).andExpect(status().isConflict());
        mvc.perform(delete(legacy + "?revision=3").with(admin)).andExpect(status().isOk())
                .andExpect(jsonPath("$.body").value("")).andExpect(jsonPath("$.title").value(""))
                .andExpect(jsonPath("$.revision").value(4));
        mvc.perform(delete(legacy + "?revision=4").with(admin)).andExpect(status().isConflict());
        mvc.perform(get(PUBLIC)).andExpect(jsonPath("$.title").value(""))
                .andExpect(jsonPath("$.notes[0].body").value("public note"));
        mvc.perform(get("/api/admin/diary").with(admin)).andExpect(jsonPath("$[0].status").value("published"));
    }

    @Test
    void deletesOnlyMatchingDraftAndRemovesDayAfterLastItem() throws Exception {
        var admin = user("writer").roles("ADMIN");
        String first = ADMIN + "/notes/" + "b".repeat(32);
        String second = ADMIN + "/notes/" + "c".repeat(32);
        mvc.perform(put(first).with(admin).contentType(MediaType.APPLICATION_JSON).content("""
                {"body":"first","revision":0,"publish":true,"title":"Shared","titleRevision":0}
                """)).andExpect(status().isOk());
        mvc.perform(put(second).with(admin).contentType(MediaType.APPLICATION_JSON).content("""
                {"body":"second","revision":0,"publish":false}
                """)).andExpect(status().isOk());
        mvc.perform(delete(first + "?revision=1").with(admin)).andExpect(status().isConflict());
        mvc.perform(delete(second + "?revision=0").with(admin)).andExpect(status().isBadRequest());
        mvc.perform(delete(second + "?revision=1").with(admin)).andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Shared")).andExpect(jsonPath("$.notes.length()").value(1))
                .andExpect(jsonPath("$.notes[0].body").value("first"));
        mvc.perform(post(first + "/unpublish?revision=1").with(admin)).andExpect(status().isOk());
        mvc.perform(delete(first + "?revision=1").with(admin)).andExpect(status().isConflict());
        mvc.perform(delete(first + "?revision=2").with(admin)).andExpect(status().isNoContent());
        mvc.perform(get(ADMIN).with(admin)).andExpect(status().isNotFound());
        mvc.perform(get("/api/admin/diary").with(admin)).andExpect(content().json("[]"));
        mvc.perform(get(PUBLIC)).andExpect(status().isNotFound());
        mvc.perform(put(ADMIN).with(admin).contentType(MediaType.APPLICATION_JSON).content(DRAFT))
                .andExpect(status().isOk());
        mvc.perform(delete(ADMIN + "/notes/legacy?revision=1").with(admin)).andExpect(status().isNoContent());
        mvc.perform(get(ADMIN).with(admin)).andExpect(status().isNotFound());
    }

    @Test
    void mixedDayKeepsLegacyDraftPrivateAndChecksNoteRevisions() throws Exception {
        var admin = user("writer").roles("ADMIN");
        String note = ADMIN + "/notes/" + "a".repeat(32);
        String data = """
                {"body":"short note","revision":0,"publish":true}
                """;
        mvc.perform(put(ADMIN).with(admin).contentType(MediaType.APPLICATION_JSON).content(DRAFT))
                .andExpect(status().isOk());
        mvc.perform(put(note).with(admin).contentType(MediaType.APPLICATION_JSON).content(data))
                .andExpect(status().isOk()).andExpect(jsonPath("$.notes[0].time").isString());
        mvc.perform(get(PUBLIC)).andExpect(jsonPath("$.title").value("")).andExpect(jsonPath("$.body").value(""))
                .andExpect(jsonPath("$.notes[0].body").value("short note"));
        mvc.perform(get("/api/diary")).andExpect(jsonPath("$[0].title").value(""));
        mvc.perform(get("/api/admin/diary").with(admin)).andExpect(jsonPath("$[0].status").value("mixed"));
        mvc.perform(put(note).with(admin).contentType(MediaType.APPLICATION_JSON).content(data))
                .andExpect(status().isConflict());
        mvc.perform(post(ADMIN + "/publish?revision=1").with(admin)).andExpect(status().isOk());
        mvc.perform(get(PUBLIC)).andExpect(jsonPath("$.body").value("private text"))
                .andExpect(jsonPath("$.notes.length()").value(1));
        mvc.perform(post(note + "/unpublish?revision=1").with(admin)).andExpect(status().isOk());
        mvc.perform(put(note).with(admin).contentType(MediaType.APPLICATION_JSON).content(data.replace(":0", ":1")))
                .andExpect(status().isConflict());
        mvc.perform(get(PUBLIC)).andExpect(jsonPath("$.notes.length()").value(0));
    }

    @Test
    void appendToNewDayKeepsMinuteAndTitleWhenAnotherNoteChanges(@Autowired JdbcTemplate jdbc) throws Exception {
        var admin = user("writer").roles("ADMIN");
        String first = ADMIN + "/notes/" + "b".repeat(32);
        String second = ADMIN + "/notes/" + "c".repeat(32);
        String draft = """
                {"body":"first","revision":0,"publish":true,"title":"Shared","titleRevision":0}
                """;
        mvc.perform(put(first).with(admin).contentType(MediaType.APPLICATION_JSON).content(draft))
                .andExpect(status().isOk()).andExpect(jsonPath("$.notes[0].revision").value(1));
        mvc.perform(put(second).with(admin).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"body\":\"second\",\"revision\":0,\"publish\":false}"))
                .andExpect(status().isOk());
        jdbc.update("UPDATE diary_notes SET recorded_at = ? WHERE id = ?", "2026-12-14 08:42:32", "c".repeat(32));
        jdbc.update("UPDATE diary_notes SET recorded_at = ? WHERE id = ?", "2026-12-14 08:42:04", "b".repeat(32));
        mvc.perform(get(PUBLIC)).andExpect(jsonPath("$.notes.length()").value(1));
        String edited = """
                {"body":"second revised","revision":1,"publish":true,"title":"Shared 2","titleRevision":2}
                """;
        mvc.perform(put(second).with(admin).contentType(MediaType.APPLICATION_JSON).content(edited))
                .andExpect(status().isOk());
        mvc.perform(get(PUBLIC)).andExpect(jsonPath("$.title").value("Shared 2"))
                .andExpect(jsonPath("$.notes[0].body").value("first"))
                .andExpect(jsonPath("$.notes[1].body").value("second revised"))
                .andExpect(jsonPath("$.notes[1].time").value("08:42"));
        mvc.perform(post(first + "/unpublish?revision=1").with(admin)).andExpect(status().isOk());
        mvc.perform(post(second + "/unpublish?revision=2").with(admin)).andExpect(status().isOk());
        mvc.perform(get("/api/diary")).andExpect(content().json("[]"));
        mvc.perform(get(ADMIN).with(admin)).andExpect(jsonPath("$.notes[0].time").value("08:42"));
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
