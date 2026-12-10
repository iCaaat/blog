package com.quzhijie.server.security;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import static org.springframework.http.HttpHeaders.AUTHORIZATION;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = "app.jwt.secret=isolated-auth-test-signing-key-0d85c25a8d2e")
class AuthSecurityTest {
    @Autowired
    private WebApplicationContext context;

    @Autowired
    private JwtTokenService tokens;

    @Test
    void requiresAnAccessTokenForPrivateEndpoints() throws Exception {
        var mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        String refreshToken = tokens.createRefreshToken("test-admin").getTokenValue();

        mvc.perform(get("/api/auth/me")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/auth/me").header(AUTHORIZATION, "Bearer " + refreshToken))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void acceptsAnIssuedAccessTokenForTheCurrentUser() throws Exception {
        var mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        var access = tokens.createAccessToken("test-admin", "ROLE_ADMIN");

        mvc.perform(get("/api/auth/me").header(AUTHORIZATION, "Bearer " + access.getTokenValue()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("test-admin"))
                .andExpect(jsonPath("$.role").value("ROLE_ADMIN"));
    }

    @Test
    void deniesPrivateEndpointsToAuthenticatedUsersWithoutAdminRole() throws Exception {
        var mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        var access = tokens.createAccessToken("test-editor", "ROLE_EDITOR");
        mvc.perform(get("/api/admin/posts").header(AUTHORIZATION, "Bearer " + access.getTokenValue()))
                .andExpect(status().isForbidden());
    }
}
