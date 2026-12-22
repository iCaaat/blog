package com.quzhijie.server.features.health;

import com.quzhijie.server.features.passcodes.PasscodeScope;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.mybatis.spring.SqlSessionTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:health;MODE=MySQL;DB_CLOSE_DELAY=-1",
        "spring.datasource.username=sa", "spring.datasource.password="
})
@Transactional
@Sql("/health-medications.sql")
class HealthFlowTest {
    private static final String MEDICATIONS = "/api/health/medications";
    private static final String CODES = "/api/admin/passcodes/health";
    private static final String HEALTH_COOKIE = PasscodeScope.HEALTH.cookieName();
    private static final String DIARY_COOKIE = PasscodeScope.DIARY.cookieName();

    @Test
    void medicationHistoryRequiresAnIndependentHealthGrant(@Autowired WebApplicationContext context,
                                                           @Autowired JdbcTemplate jdbc,
                                                           @Autowired SqlSessionTemplate sessions) throws Exception {
        MockMvc mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        var admin = user("writer").roles("ADMIN");
        mvc.perform(get(MEDICATIONS)).andExpect(status().isUnauthorized());
        mvc.perform(head(MEDICATIONS)).andExpect(status().isUnauthorized());
        mvc.perform(get(MEDICATIONS).with(admin)).andExpect(status().isUnauthorized());
        mvc.perform(get(CODES)).andExpect(status().isUnauthorized());
        mvc.perform(get(CODES).with(user("reader").roles("USER"))).andExpect(status().isForbidden());

        mvc.perform(post(CODES).with(admin).contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"label":"Health test","passcode":"health-fixture","validityHours":2}
                        """)).andExpect(status().isNoContent());
        mvc.perform(post("/api/admin/passcodes/diary").with(admin).contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"label":"Diary test","passcode":"diary-fixture"}
                        """)).andExpect(status().isNoContent());
        mvc.perform(get(CODES).with(admin)).andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].label").value("Health test"))
                .andExpect(jsonPath("$[0].validityHours").value(2));
        mvc.perform(post("/api/health/unlock").contentType(MediaType.APPLICATION_JSON)
                .content("{\"passcode\":\"diary-fixture\"}")).andExpect(status().isUnauthorized());
        Cookie diary = mvc.perform(post("/api/diary/unlock").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"passcode\":\"diary-fixture\"}"))
                .andExpect(status().isNoContent()).andReturn().getResponse().getCookie(DIARY_COOKIE);
        mvc.perform(get(MEDICATIONS).cookie(diary)).andExpect(status().isUnauthorized());
        mvc.perform(get(MEDICATIONS).cookie(new Cookie(HEALTH_COOKIE, diary.getValue())))
                .andExpect(status().isUnauthorized());

        Cookie health = mvc.perform(post("/api/health/unlock").secure(true).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"passcode\":\"health-fixture\"}"))
                .andExpect(status().isNoContent())
                .andExpect(header().string("Set-Cookie", containsString("Max-Age=7200")))
                .andExpect(header().string("Set-Cookie", containsString("Path=/api/health")))
                .andExpect(header().string("Set-Cookie", containsString("HttpOnly")))
                .andExpect(header().string("Set-Cookie", containsString("Secure")))
                .andExpect(header().string("Set-Cookie", containsString("SameSite=Strict")))
                .andReturn().getResponse().getCookie(HEALTH_COOKIE);
        mvc.perform(get("/api/diary").cookie(new Cookie(DIARY_COOKIE, health.getValue())))
                .andExpect(status().isUnauthorized());
        mvc.perform(get(MEDICATIONS).cookie(health)).andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", containsString("no-store")))
                .andExpect(jsonPath("$.length()").value(0));

        jdbc.update("""
                INSERT INTO health_medications (id, medication_date, medication_name, dosage, frequency, notes)
                VALUES ('11111111-1111-1111-1111-111111111111', '2026-12-14', 'Fixture A', 'test dose', 'test frequency', 'test note'),
                       ('22222222-2222-2222-2222-222222222222', '2026-12-16', 'Fixture B', NULL, NULL, NULL)
                """);
        // The test inserts fixtures through JDBC inside the same transaction as the earlier read.
        sessions.clearCache();
        mvc.perform(get(MEDICATIONS).cookie(health)).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].medicationDate").value("2026-12-16"))
                .andExpect(jsonPath("$[0].medicationName").value("Fixture B"))
                .andExpect(jsonPath("$[0].medicationTime").isEmpty())
                .andExpect(jsonPath("$[1].notes").value("test note"));
        mvc.perform(get(MEDICATIONS)).andExpect(status().isUnauthorized());
        mvc.perform(post(MEDICATIONS).cookie(health).contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isUnauthorized());

        String id = jdbc.queryForObject("SELECT id FROM access_passcodes WHERE scope='HEALTH'", String.class);
        mvc.perform(patch(CODES + "/" + id + "/validity").with(admin).contentType(MediaType.APPLICATION_JSON)
                .content("{\"validityHours\":24}")).andExpect(status().isNoContent());
        mvc.perform(get(MEDICATIONS).cookie(health)).andExpect(status().isUnauthorized());
    }

    @Test
    void recordsEveryDoseAndSafelyCorrectsIt(@Autowired WebApplicationContext context) throws Exception {
        MockMvc mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        var admin = user("writer").roles("ADMIN");
        mvc.perform(post(CODES).with(admin).contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"label":"Record test","passcode":"dose-fixture"}
                        """)).andExpect(status().isNoContent());
        Cookie health = mvc.perform(post("/api/health/unlock").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"passcode\":\"dose-fixture\"}"))
                .andExpect(status().isNoContent()).andReturn().getResponse().getCookie(HEALTH_COOKIE);
        String first = MEDICATIONS + "/11111111-1111-1111-1111-111111111111";
        String second = MEDICATIONS + "/22222222-2222-2222-2222-222222222222";
        String third = MEDICATIONS + "/33333333-3333-3333-3333-333333333333";
        String noon = """
                {"medicationDate":"2026-12-22","medicationTime":"12:15","medicationName":"Fixture A",
                 "dosage":"test dose","frequency":"","notes":"test note","revision":0}
                """;
        String evening = noon.replace("12:15", "19:40");

        mvc.perform(put(first).header("X-Blog-Health", "1")
                .contentType(MediaType.APPLICATION_JSON).content(noon)).andExpect(status().isUnauthorized());
        mvc.perform(put(first).cookie(health).contentType(MediaType.APPLICATION_JSON).content(noon))
                .andExpect(status().isForbidden());
        mvc.perform(put(first).cookie(health).header("X-Blog-Health", "1")
                .contentType(MediaType.APPLICATION_JSON).content(noon.replace("\"12:15\"", "null")))
                .andExpect(status().isBadRequest());
        mvc.perform(put(first).cookie(health).header("X-Blog-Health", "1")
                .contentType(MediaType.APPLICATION_JSON).content(noon))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.medicationTime").value(startsWith("12:15")))
                .andExpect(jsonPath("$.revision").value(1));
        // A retry of the same save must not add another dose.
        mvc.perform(put(first).cookie(health).header("X-Blog-Health", "1")
                .contentType(MediaType.APPLICATION_JSON).content(noon)).andExpect(status().isOk());
        mvc.perform(put(second).cookie(health).header("X-Blog-Health", "1")
                .contentType(MediaType.APPLICATION_JSON).content(evening)).andExpect(status().isOk());
        mvc.perform(put(third).cookie(health).header("X-Blog-Health", "1")
                .contentType(MediaType.APPLICATION_JSON).content(noon)).andExpect(status().isOk());
        mvc.perform(get(MEDICATIONS).cookie(health)).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(3))
                .andExpect(jsonPath("$[0].medicationTime").value(startsWith("19:40")));

        String edited = noon.replace("12:15", "12:45").replace("\"revision\":0", "\"revision\":1");
        mvc.perform(put(first).cookie(health).header("X-Blog-Health", "1")
                .contentType(MediaType.APPLICATION_JSON).content(edited))
                .andExpect(status().isOk()).andExpect(jsonPath("$.revision").value(2));
        mvc.perform(put(first).cookie(health).header("X-Blog-Health", "1")
                .contentType(MediaType.APPLICATION_JSON).content(edited))
                .andExpect(status().isOk()).andExpect(jsonPath("$.revision").value(2));
        mvc.perform(put(first).cookie(health).header("X-Blog-Health", "1")
                .contentType(MediaType.APPLICATION_JSON).content(edited.replace("12:45", "12:00")))
                .andExpect(status().isConflict());
        mvc.perform(delete(first + "?revision=2").cookie(health)).andExpect(status().isForbidden());
        mvc.perform(delete(first + "?revision=1").cookie(health).header("X-Blog-Health", "1"))
                .andExpect(status().isConflict());
        mvc.perform(delete(first + "?revision=2").cookie(health).header("X-Blog-Health", "1"))
                .andExpect(status().isNoContent());
        mvc.perform(delete(first + "?revision=2").cookie(health).header("X-Blog-Health", "1"))
                .andExpect(status().isNoContent());
        mvc.perform(get(MEDICATIONS).cookie(health)).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2));
    }
}
