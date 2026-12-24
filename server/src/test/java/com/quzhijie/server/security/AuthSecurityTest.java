package com.quzhijie.server.security;

import com.quzhijie.server.features.auth.dto.TokenResponse;
import com.quzhijie.server.features.auth.mapper.AdminUserMapper;
import com.quzhijie.server.features.auth.service.AuthService;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import static org.springframework.http.HttpHeaders.AUTHORIZATION;
import static org.springframework.http.HttpHeaders.SET_COOKIE;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.allOf;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "app.jwt.secret=isolated-auth-test-signing-key-0d85c25a8d2e", "spring.ai.model.chat=none",
        "spring.datasource.url=jdbc:h2:mem:auth-security;MODE=MySQL;DB_CLOSE_DELAY=-1",
        "spring.datasource.username=sa", "spring.datasource.password=",
        "app.ai.encryption-key=AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA="
})
@Sql("/ai-settings-test.sql")
class AuthSecurityTest {
    @Autowired
    private WebApplicationContext context;

    @Autowired
    private JwtTokenService tokens;

    @MockitoBean
    private AuthService auth;

    @MockitoBean
    private AdminUserMapper users;

    @Autowired
    private JdbcTemplate jdbc;

    @BeforeEach
    void accounts() {
        when(users.activeVersion("test-admin", "ROLE_ADMIN")).thenReturn(0);
        when(users.activeVersion("test-editor", "ROLE_EDITOR")).thenReturn(0);
    }

    @Test
    void rememberedLoginRotatesTheRefreshCookieAndRevokesItOnLogout() throws Exception {
        var mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        when(auth.login("test-admin", "test-password"))
                .thenReturn(new TokenResponse("access-one", "refresh-one", "test-admin", "ROLE_ADMIN"));
        var access = tokens.createAccessToken("test-admin", "ROLE_ADMIN", 0).getTokenValue();
        when(auth.refresh("refresh-one"))
                .thenReturn(new TokenResponse(access, "refresh-two", "test-admin", "ROLE_ADMIN"));

        mvc.perform(post("/api/auth/login").secure(true).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"username":"test-admin","password":"test-password","remember":true}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").value("access-one"))
                .andExpect(jsonPath("$.refreshToken").doesNotHaveJsonPath())
                .andExpect(header().string(SET_COOKIE, allOf(containsString("blog_admin_refresh=refresh-one"),
                        containsString("HttpOnly"), containsString("SameSite=Strict"), containsString("Secure"),
                        containsString("Path=/api/auth"), containsString("Max-Age=604800"))));

        mvc.perform(post("/api/auth/refresh").cookie(new Cookie("blog_admin_refresh", "refresh-one")))
                .andExpect(status().isUnauthorized());
        mvc.perform(post("/api/auth/refresh").header("X-Blog-Session", "1")
                        .cookie(new Cookie("blog_admin_refresh", "refresh-one")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.refreshToken").doesNotHaveJsonPath())
                .andExpect(header().string(SET_COOKIE, containsString("blog_admin_refresh=refresh-two")));
        mvc.perform(post("/api/auth/logout").header("X-Blog-Session", "1")
                        .header(AUTHORIZATION, "Bearer " + access)
                        .cookie(new Cookie("blog_admin_refresh", "refresh-two")))
                .andExpect(status().isNoContent())
                .andExpect(header().string(SET_COOKIE, containsString("Max-Age=0")));
        verify(auth).logout("test-admin", "refresh-two");
    }

    @Test
    void requiresAnAccessTokenForPrivateEndpoints() throws Exception {
        var mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        String refreshToken = tokens.createRefreshToken("test-admin", 0).getTokenValue();

        mvc.perform(get("/api/auth/me")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/auth/me").header(AUTHORIZATION, "Bearer " + refreshToken))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void acceptsAnIssuedAccessTokenForTheCurrentUser() throws Exception {
        var mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        var access = tokens.createAccessToken("test-admin", "ROLE_ADMIN", 0);

        mvc.perform(get("/api/auth/me").header(AUTHORIZATION, "Bearer " + access.getTokenValue()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("test-admin"))
                .andExpect(jsonPath("$.role").value("ROLE_ADMIN"));
    }

    @Test
    void deniesPrivateEndpointsToAuthenticatedUsersWithoutAdminRole() throws Exception {
        var mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        var access = tokens.createAccessToken("test-editor", "ROLE_EDITOR", 0);
        mvc.perform(get("/api/admin/posts").header(AUTHORIZATION, "Bearer " + access.getTokenValue()))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/auth/password").header(AUTHORIZATION, "Bearer " + access.getTokenValue()))
                .andExpect(status().isForbidden());
    }

    @Test
    void learningRequiresAdminAndReportsDisabledModel() throws Exception {
        var mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        var admin = tokens.createAccessToken("test-admin", "ROLE_ADMIN", 0);
        var editor = tokens.createAccessToken("test-editor", "ROLE_EDITOR", 0);
        String path = "/api/admin/learning/chat";
        String data = "{\"question\":\"Hello\"}";
        mvc.perform(post(path).contentType(MediaType.APPLICATION_JSON).content(data))
                .andExpect(status().isUnauthorized());
        mvc.perform(post(path).header(AUTHORIZATION, "Bearer " + editor.getTokenValue())
                        .contentType(MediaType.APPLICATION_JSON).content(data))
                .andExpect(status().isForbidden());
        mvc.perform(post(path).header(AUTHORIZATION, "Bearer " + admin.getTokenValue())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"question\":\" \"}"))
                .andExpect(status().isBadRequest());
        mvc.perform(post(path).header(AUTHORIZATION, "Bearer " + admin.getTokenValue())
                        .contentType(MediaType.APPLICATION_JSON).content(data))
                .andExpect(status().isServiceUnavailable());
        path = "/api/admin/learning/responses";
        mvc.perform(post(path).contentType(MediaType.APPLICATION_JSON).content(data))
                .andExpect(status().isUnauthorized());
        mvc.perform(post(path).header(AUTHORIZATION, "Bearer " + editor.getTokenValue())
                        .contentType(MediaType.APPLICATION_JSON).content(data))
                .andExpect(status().isForbidden());
        mvc.perform(post(path).header(AUTHORIZATION, "Bearer " + admin.getTokenValue())
                        .contentType(MediaType.APPLICATION_JSON).content(data))
                .andExpect(status().isServiceUnavailable());
    }

    @Test
    void aiConfigurationRequiresAdministratorAndDoesNotExposeKey() throws Exception {
        var mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        var admin = tokens.createAccessToken("test-admin", "ROLE_ADMIN", 0).getTokenValue();
        var editor = tokens.createAccessToken("test-editor", "ROLE_EDITOR", 0).getTokenValue();
        mvc.perform(get("/api/admin/ai/config")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/admin/ai/config").header(AUTHORIZATION, "Bearer " + editor))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/admin/ai/config").header(AUTHORIZATION, "Bearer " + admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.apiKey").doesNotHaveJsonPath())
                .andExpect(jsonPath("$.encryptedKey").doesNotHaveJsonPath());
        mvc.perform(post("/api/admin/ai/test")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/admin/ai/test").header(AUTHORIZATION, "Bearer " + editor))
                .andExpect(status().isForbidden());
        String draft = """
                {"enabled":false,"baseUrl":"https://example.test/v1","modelName":"test",
                 "apiType":"RESPONSES","apiKey":"test-only-key","revision":0}
                """;
        mvc.perform(put("/api/admin/ai/config").contentType(MediaType.APPLICATION_JSON).content(draft))
                .andExpect(status().isUnauthorized());
        mvc.perform(put("/api/admin/ai/config").header(AUTHORIZATION, "Bearer " + editor)
                        .contentType(MediaType.APPLICATION_JSON).content(draft))
                .andExpect(status().isForbidden());
        mvc.perform(put("/api/admin/ai/config").header(AUTHORIZATION, "Bearer " + admin)
                        .contentType(MediaType.APPLICATION_JSON).content(draft))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.revision").value(1))
                .andExpect(jsonPath("$.keySource").value("DATABASE"))
                .andExpect(jsonPath("$.apiKey").doesNotHaveJsonPath());
        String encrypted = jdbc.queryForObject("SELECT encrypted_key FROM ai_settings WHERE id = 1", String.class);
        assertNotNull(encrypted);
        assertNotEquals("test-only-key", encrypted);
        mvc.perform(get("/api/admin/ai/config").header(AUTHORIZATION, "Bearer " + admin))
                .andExpect(status().isOk()).andExpect(jsonPath("$.modelName").value("test"))
                .andExpect(jsonPath("$.apiType").value("RESPONSES"));
        mvc.perform(put("/api/admin/ai/config").header(AUTHORIZATION, "Bearer " + admin)
                        .contentType(MediaType.APPLICATION_JSON).content(draft.replace("test-only-key", "")
                                .replace("\"test\"", "\"updated\"").replace("\"revision\":0", "\"revision\":1")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.revision").value(2));
        org.junit.jupiter.api.Assertions.assertEquals(encrypted,
                jdbc.queryForObject("SELECT encrypted_key FROM ai_settings WHERE id = 1", String.class));
    }
}
