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
    private static final String STATUS = "/api/health/status";
    private static final String CODES = "/api/admin/passcodes/health";
    private static final String HEALTH_COOKIE = PasscodeScope.HEALTH.cookieName();
    private static final String DIARY_COOKIE = PasscodeScope.DIARY.cookieName();

    @Test
    void healthStatusRequiresItsOwnGrantAndSupportsRecordsWithRecoveryAndTimestamps(
            @Autowired WebApplicationContext context) throws Exception {
        MockMvc mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        var admin = user("writer").roles("ADMIN");
        mvc.perform(get(STATUS)).andExpect(status().isUnauthorized());
        mvc.perform(head(STATUS)).andExpect(status().isUnauthorized());
        mvc.perform(post(CODES).with(admin).contentType(MediaType.APPLICATION_JSON)
                .content("{\"label\":\"Status test\",\"passcode\":\"status-fixture\"}"))
                .andExpect(status().isNoContent());
        Cookie health = mvc.perform(post("/api/health/unlock").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"passcode\":\"status-fixture\"}"))
                .andExpect(status().isNoContent()).andReturn().getResponse().getCookie(HEALTH_COOKIE);
        mvc.perform(get(STATUS).cookie(health)).andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", containsString("no-store")))
                .andExpect(jsonPath("$.abnormalities.length()").value(0))
                .andExpect(jsonPath("$.measurements.length()").value(0));

        String abnormality = "/api/health/abnormalities/11111111-1111-1111-1111-111111111111";
        String measure = "/api/health/measurements/22222222-2222-2222-2222-222222222222";
        String weightOnly = "/api/health/measurements/33333333-3333-3333-3333-333333333333";
        String finding = """
                {"region":"FRONT_RIGHT_EYE","title":"Test finding","description":"Fixture detail",
                 "observedAt":"2026-12-22T09:20","resolvedAt":null,"revision":0}
                """;
        String readings = """
                {"measuredAt":"2026-12-22T07:00","heightCm":170.5,"weightKg":65.25,
                 "systolic":120,"diastolic":80,"revision":0}
                """;
        mvc.perform(put(abnormality).header("X-Blog-Health", "1").contentType(MediaType.APPLICATION_JSON)
                .content(finding)).andExpect(status().isUnauthorized());
        mvc.perform(put(abnormality).cookie(health).contentType(MediaType.APPLICATION_JSON)
                .content(finding)).andExpect(status().isForbidden());
        mvc.perform(put(abnormality).cookie(health).header("X-Blog-Health", "1")
                .contentType(MediaType.APPLICATION_JSON).content(finding.replace("FRONT_RIGHT_EYE", "UNKNOWN")))
                .andExpect(status().isBadRequest());
        mvc.perform(put(abnormality).cookie(health).header("X-Blog-Health", "1")
                .contentType(MediaType.APPLICATION_JSON).content(finding))
                .andExpect(status().isOk()).andExpect(jsonPath("$.revision").value(1));
        mvc.perform(put(abnormality).cookie(health).header("X-Blog-Health", "1")
                .contentType(MediaType.APPLICATION_JSON).content(finding)).andExpect(status().isOk());
        String recovered = finding.replace("\"resolvedAt\":null", "\"resolvedAt\":\"2026-12-22T18:30\"")
                .replace("\"revision\":0", "\"revision\":1");
        mvc.perform(put(abnormality).cookie(health).header("X-Blog-Health", "1")
                .contentType(MediaType.APPLICATION_JSON).content(recovered))
                .andExpect(status().isOk()).andExpect(jsonPath("$.resolvedAt").value(startsWith("2026-12-22T18:30")))
                .andExpect(jsonPath("$.revision").value(2));

        mvc.perform(put(measure).cookie(health).header("X-Blog-Health", "1")
                .contentType(MediaType.APPLICATION_JSON).content(readings.replace("\"diastolic\":80", "\"diastolic\":null")))
                .andExpect(status().isBadRequest());
        mvc.perform(put(measure).cookie(health).header("X-Blog-Health", "1")
                .contentType(MediaType.APPLICATION_JSON).content(readings)).andExpect(status().isOk())
                .andExpect(jsonPath("$.heightCm").value(170.5));
        mvc.perform(put(measure).cookie(health).header("X-Blog-Health", "1")
                .contentType(MediaType.APPLICATION_JSON).content(readings)).andExpect(status().isOk());
        mvc.perform(put(weightOnly).cookie(health).header("X-Blog-Health", "1")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"measuredAt\":\"2026-12-22T19:45\",\"weightKg\":65.1,\"revision\":0}"))
                .andExpect(status().isOk());
        mvc.perform(get(STATUS).cookie(health)).andExpect(status().isOk())
                .andExpect(jsonPath("$.abnormalities.length()").value(1))
                .andExpect(jsonPath("$.abnormalities[0].region").value("FRONT_RIGHT_EYE"))
                .andExpect(jsonPath("$.measurements.length()").value(2))
                .andExpect(jsonPath("$.measurements[0].measuredAt").value(startsWith("2026-12-22T19:45")))
                .andExpect(jsonPath("$.measurements[1].systolic").value(120));
        mvc.perform(delete(abnormality + "?revision=1").cookie(health).header("X-Blog-Health", "1"))
                .andExpect(status().isConflict());
        mvc.perform(delete(abnormality + "?revision=2").cookie(health).header("X-Blog-Health", "1"))
                .andExpect(status().isNoContent());
        mvc.perform(delete(measure + "?revision=1").cookie(health).header("X-Blog-Health", "1"))
                .andExpect(status().isNoContent());
        mvc.perform(get(STATUS).cookie(health)).andExpect(status().isOk())
                .andExpect(jsonPath("$.abnormalities.length()").value(0))
                .andExpect(jsonPath("$.measurements.length()").value(1));

        String bothEyes = "/api/health/abnormalities/44444444-4444-4444-4444-444444444444";
        String ent = "/api/health/abnormalities/55555555-5555-5555-5555-555555555555";
        String wholeBody = "/api/health/abnormalities/66666666-6666-6666-6666-666666666666";
        String tooLongDuration = "长".repeat(61);
        mvc.perform(put(bothEyes).cookie(health).header("X-Blog-Health", "1")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"region\":\"FRONT_EYES\",\"title\":\"双眼干涩\",\"duration\":\"" + tooLongDuration
                        + "\",\"observedAt\":\"2026-12-23T08:00\",\"resolvedAt\":null,\"revision\":0}"))
                .andExpect(status().isBadRequest());
        String eyesPayload = """
                {"region":"FRONT_EYES","title":"双眼干涩","description":"看屏久","duration":" 约 2 小时 ",
                 "observedAt":"2026-12-23T08:00","resolvedAt":null,"revision":0}
                """;
        mvc.perform(put(bothEyes).cookie(health).header("X-Blog-Health", "1")
                .contentType(MediaType.APPLICATION_JSON).content(eyesPayload))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.region").value("FRONT_EYES"))
                .andExpect(jsonPath("$.duration").value("约 2 小时"));
        mvc.perform(put(bothEyes).cookie(health).header("X-Blog-Health", "1")
                .contentType(MediaType.APPLICATION_JSON)
                .content(eyesPayload.replace("\"resolvedAt\":null", "\"resolvedAt\":\"2026-12-23T11:00\"")
                        .replace("\"revision\":0", "\"revision\":1")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.duration").value("约 2 小时"))
                .andExpect(jsonPath("$.resolvedAt").value(startsWith("2026-12-23T11:00")));
        mvc.perform(put(ent).cookie(health).header("X-Blog-Health", "1")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"region":"FRONT_ENT","title":"耳鼻喉不适","duration":"   ",
                         "observedAt":"2026-12-23T09:00","resolvedAt":null,"revision":0}
                        """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.region").value("FRONT_ENT"))
                .andExpect(jsonPath("$.duration").isEmpty());
        mvc.perform(put(wholeBody).cookie(health).header("X-Blog-Health", "1")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"region":"GENERAL_WHOLE_BODY","title":"轻微乏力",
                         "observedAt":"2026-12-23T10:00","resolvedAt":null,"revision":0}
                        """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.region").value("GENERAL_WHOLE_BODY"))
                .andExpect(jsonPath("$.duration").isEmpty());
        mvc.perform(get(STATUS).cookie(health)).andExpect(status().isOk())
                .andExpect(jsonPath("$.abnormalities.length()").value(3));
    }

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
        mvc.perform(get("/api/health/medicines").cookie(diary)).andExpect(status().isUnauthorized());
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
        mvc.perform(put(MEDICATIONS + "/22222222-2222-2222-2222-222222222222").cookie(health)
                .header("X-Blog-Health", "1").contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"medicationDate":"2026-12-16","medicationTime":"12:30","medicineId":null,"revision":1}
                        """)).andExpect(status().isOk()).andExpect(jsonPath("$.medicationName").value("Fixture B"));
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
        String catalogPath = "/api/admin/health/medicines/44444444-4444-4444-4444-444444444444";
        String medicine = """
                {"name":"Fixture A","specification":"test spec","defaultDosage":"test dose",
                 "defaultFrequency":"test frequency","active":true,"revision":0}
                """;
        mvc.perform(put(catalogPath).contentType(MediaType.APPLICATION_JSON).content(medicine))
                .andExpect(status().isUnauthorized());
        mvc.perform(put(catalogPath).with(admin).contentType(MediaType.APPLICATION_JSON).content(medicine))
                .andExpect(status().isOk()).andExpect(jsonPath("$.name").value("Fixture A"));
        mvc.perform(get("/api/health/medicines")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/health/medicines").cookie(health)).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].defaultDosage").value("test dose"));
        String noon = """
                {"medicationDate":"2026-12-22","medicationTime":"12:15","medicineId":"44444444-4444-4444-4444-444444444444",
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
                .contentType(MediaType.APPLICATION_JSON).content(noon.replace("\"44444444-4444-4444-4444-444444444444\"", "null")))
                .andExpect(status().isBadRequest());
        mvc.perform(put(first).cookie(health).header("X-Blog-Health", "1")
                .contentType(MediaType.APPLICATION_JSON).content(noon))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.medicationTime").value(startsWith("12:15")))
                .andExpect(jsonPath("$.medicationName").value("Fixture A"))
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

        mvc.perform(put(catalogPath).with(admin).contentType(MediaType.APPLICATION_JSON)
                .content(medicine.replace("Fixture A", "Renamed").replace("\"active\":true", "\"active\":false")
                        .replace("\"revision\":0", "\"revision\":1")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.active").value(false));
        mvc.perform(get("/api/health/medicines").cookie(health)).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
        mvc.perform(put(MEDICATIONS + "/55555555-5555-5555-5555-555555555555").cookie(health)
                .header("X-Blog-Health", "1").contentType(MediaType.APPLICATION_JSON).content(noon))
                .andExpect(status().isBadRequest());

        String edited = noon.replace("12:15", "12:45").replace("\"revision\":0", "\"revision\":1");
        mvc.perform(put(first).cookie(health).header("X-Blog-Health", "1")
                .contentType(MediaType.APPLICATION_JSON).content(edited))
                .andExpect(status().isOk()).andExpect(jsonPath("$.revision").value(2))
                .andExpect(jsonPath("$.medicationName").value("Fixture A"));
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
