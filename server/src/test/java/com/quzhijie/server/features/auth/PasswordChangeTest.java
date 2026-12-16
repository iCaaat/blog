package com.quzhijie.server.features.auth;

import com.quzhijie.server.features.auth.service.AuthService;
import com.quzhijie.server.features.auth.service.RedisTokenSessionService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import java.util.List;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = {"spring.datasource.url=jdbc:h2:mem:password;MODE=MySQL;DB_CLOSE_DELAY=-1",
        "spring.datasource.username=sa", "spring.datasource.password="})
class PasswordChangeTest {
    @MockitoBean
    private RedisTokenSessionService sessions;

    @Test
    void changeRevokesBothTokenTypesForThisAccountOnly(@Autowired WebApplicationContext context,
            @Autowired JdbcTemplate db, @Autowired PasswordEncoder passwords, @Autowired AuthService auth) throws Exception {
        db.execute("""
                CREATE TABLE admin_users (id BIGINT AUTO_INCREMENT PRIMARY KEY, username VARCHAR(50) UNIQUE,
                    password_hash VARCHAR(255), session_version INT DEFAULT 0 NOT NULL, role VARCHAR(50),
                    enabled BOOLEAN, created_at TIMESTAMP, updated_at TIMESTAMP, last_login_at TIMESTAMP)
                """);
        for (String name : new String[]{"writer", "other"}) {
            db.update("INSERT INTO admin_users(username,password_hash,role,enabled) VALUES(?,?,'ROLE_ADMIN',true)",
                    name, passwords.encode("old-fixture-password"));
        }
        var mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        var first = auth.login("writer", "old-fixture-password");
        var second = auth.login("writer", "old-fixture-password");
        var other = auth.login("other", "old-fixture-password");
        var change = post("/api/auth/password").contentType(MediaType.APPLICATION_JSON);
        var payload = """
                {"currentPassword":"old-fixture-password","newPassword":"new-fixture-password"}
                """;
        mvc.perform(change.content(payload)).andExpect(status().isUnauthorized());
        change.header("Authorization", "Bearer " + first.accessToken());
        mvc.perform(change.content(payload.replace("old-", "wrong-"))).andExpect(status().isUnprocessableContent());
        mvc.perform(change.content(payload.replace("new-", "old-"))).andExpect(status().isBadRequest());
        mvc.perform(change.content(payload.replace("new-fixture-password", "short"))).andExpect(status().isBadRequest());
        mvc.perform(change.content(payload.replace("new-fixture-password", "林".repeat(25)))).andExpect(status().isBadRequest());
        mvc.perform(change.content(payload)).andExpect(status().isNoContent())
                .andExpect(header().string("Set-Cookie", containsString("Max-Age=0")));
        for (var old : List.of(first, second)) {
            mvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + old.accessToken()))
                    .andExpect(status().isUnauthorized());
            mvc.perform(post("/api/auth/refresh").contentType(MediaType.APPLICATION_JSON)
                    .content("{\"refreshToken\":\"" + old.refreshToken() + "\"}")).andExpect(status().isUnauthorized());
        }
        verify(sessions, never()).rotate(any(), any(), any());
        mvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + other.accessToken()))
                .andExpect(status().isOk());
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"username":"writer","password":"old-fixture-password","remember":false}
                        """)).andExpect(status().isUnauthorized());
        var next = auth.login("writer", "new-fixture-password");
        mvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + next.accessToken()))
                .andExpect(status().isOk());
    }
}
