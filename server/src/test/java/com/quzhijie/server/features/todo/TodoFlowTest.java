package com.quzhijie.server.features.todo;

import com.quzhijie.server.features.passcodes.PasscodeScope;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import com.jayway.jsonpath.JsonPath;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:todo;MODE=MySQL;DB_CLOSE_DELAY=-1",
        "spring.datasource.username=sa", "spring.datasource.password="
})
@Transactional
@Sql("/todo-snapshots.sql")
class TodoFlowTest {
    private static final String SNAPSHOT = "/api/todo/snapshot";
    private static final String CODES = "/api/admin/passcodes/todo";
    private static final String TODO_COOKIE = PasscodeScope.TODO.cookieName();
    private static final String DIARY_COOKIE = PasscodeScope.DIARY.cookieName();

    @Test
    void todoRequiresIndependentPasscodeAndTracksVersionsOptimistically(
            @Autowired WebApplicationContext context) throws Exception {
        MockMvc mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        var admin = user("writer").roles("ADMIN");

        mvc.perform(get(SNAPSHOT)).andExpect(status().isUnauthorized());
        mvc.perform(head(SNAPSHOT)).andExpect(status().isUnauthorized());

        mvc.perform(post("/api/admin/passcodes/diary").with(admin).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"label\":\"Diary\",\"passcode\":\"diary-fixture\"}"))
                .andExpect(status().isNoContent());
        mvc.perform(post(CODES).with(admin).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"label\":\"Todo\",\"passcode\":\"todo-fixture\",\"validityHours\":4}"))
                .andExpect(status().isNoContent());

        Cookie diary = mvc.perform(post("/api/diary/unlock").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"passcode\":\"diary-fixture\"}"))
                .andExpect(status().isNoContent()).andReturn().getResponse().getCookie(DIARY_COOKIE);
        mvc.perform(get(SNAPSHOT).cookie(diary)).andExpect(status().isUnauthorized());
        mvc.perform(get(SNAPSHOT).cookie(new Cookie(TODO_COOKIE, diary.getValue())))
                .andExpect(status().isUnauthorized());

        Cookie todo = mvc.perform(post("/api/todo/unlock").secure(true).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"passcode\":\"todo-fixture\"}"))
                .andExpect(status().isNoContent())
                .andExpect(header().string("Set-Cookie", containsString("Max-Age=14400")))
                .andExpect(header().string("Set-Cookie", containsString("Path=/api/todo")))
                .andExpect(header().string("Set-Cookie", containsString("HttpOnly")))
                .andExpect(header().string("Set-Cookie", containsString("Secure")))
                .andExpect(header().string("Set-Cookie", containsString("SameSite=Strict")))
                .andReturn().getResponse().getCookie(TODO_COOKIE);

        mvc.perform(get(SNAPSHOT).cookie(todo))
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", containsString("no-store")))
                .andExpect(jsonPath("$.schemaVersion").value(1))
                .andExpect(jsonPath("$.version").value(0))
                .andExpect(jsonPath("$.data.tasks.length()").value(0));

        String initial = """
                {
                  "schemaVersion": 1,
                  "baseVersion": 0,
                  "data": {
                    "groups": [{"id": "g1", "name": "日常", "color": "#4b9b72", "collapsed": false}],
                    "tasks": [{
                      "id": "t1", "text": "一级任务", "done": false, "collapsed": false, "groupId": "g1",
                      "childListStyle": "decimal",
                      "reminder": "2026-12-30T09:00",
                      "reminderAt": "2026-12-30T01:00:00.000Z",
                      "repeat": "workday",
                      "children": [{
                        "id": "t2", "text": "二级任务", "done": false, "collapsed": false, "groupId": "",
                        "children": [{
                          "id": "t3", "text": "三级任务", "done": true, "collapsed": false, "groupId": "",
                          "children": []
                        }]
                      }]
                    }],
                    "taskPlacement": {"level1": "top", "level2": "bottom", "level3": "bottom"}
                  }
                }
                """;

        mvc.perform(put(SNAPSHOT).header("X-Blog-Todo", "1").contentType(MediaType.APPLICATION_JSON).content(initial))
                .andExpect(status().isUnauthorized());
        mvc.perform(put(SNAPSHOT).cookie(todo).contentType(MediaType.APPLICATION_JSON).content(initial))
                .andExpect(status().isForbidden());

        // Invalid schema version / missing group / invalid depth
        mvc.perform(put(SNAPSHOT).cookie(todo).header("X-Blog-Todo", "1").contentType(MediaType.APPLICATION_JSON)
                        .content(initial.replace("\"schemaVersion\": 1", "\"schemaVersion\": 2")))
                .andExpect(status().isBadRequest());
        mvc.perform(put(SNAPSHOT).cookie(todo).header("X-Blog-Todo", "1").contentType(MediaType.APPLICATION_JSON)
                        .content(initial.replace("\"groupId\": \"g1\"", "\"groupId\": \"missing\"")))
                .andExpect(status().isBadRequest());
        mvc.perform(put(SNAPSHOT).cookie(todo).header("X-Blog-Todo", "1").contentType(MediaType.APPLICATION_JSON)
                        .content(initial.replace("\"repeat\": \"workday\"", "\"repeat\": \"hourly\"")))
                .andExpect(status().isBadRequest());
        mvc.perform(put(SNAPSHOT).cookie(todo).header("X-Blog-Todo", "1").contentType(MediaType.APPLICATION_JSON)
                        .content(initial.replace("\"children\": []",
                                "\"children\": [{\"id\":\"t4\",\"text\":\"四级\",\"done\":false,\"collapsed\":false,\"groupId\":\"\",\"children\":[]}]")))
                .andExpect(status().isBadRequest());

        // Initial save: version 0 -> 1
        mvc.perform(put(SNAPSHOT).cookie(todo).header("X-Blog-Todo", "1").contentType(MediaType.APPLICATION_JSON).content(initial))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.version").value(1))
                .andExpect(jsonPath("$.data.tasks[0].children[0].children[0].text").value("三级任务"))
                .andExpect(jsonPath("$.data.taskPlacement.level1").value("top"));

        // Stale baseVersion 0 -> 409 Conflict
        mvc.perform(put(SNAPSHOT).cookie(todo).header("X-Blog-Todo", "1").contentType(MediaType.APPLICATION_JSON).content(initial))
                .andExpect(status().isConflict());

        // Next save: version 1 -> 2
        String second = initial.replace("\"baseVersion\": 0", "\"baseVersion\": 1")
                .replace("\"text\": \"一级任务\"", "\"text\": \"已更新任务\"");
        mvc.perform(put(SNAPSHOT).cookie(todo).header("X-Blog-Todo", "1").contentType(MediaType.APPLICATION_JSON).content(second))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.version").value(2))
                .andExpect(jsonPath("$.data.tasks[0].text").value("已更新任务"));

        mvc.perform(get(SNAPSHOT).cookie(todo))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.version").value(2))
                .andExpect(jsonPath("$.data.groups[0].name").value("日常"))
                .andExpect(jsonPath("$.data.tasks[0].childListStyle").value("decimal"));
    }

    @Test
    void desktopSyncProtocolInteroperatesWithWebAndKeepsHistory(
            @Autowired WebApplicationContext context) throws Exception {
        MockMvc mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        var admin = user("writer").roles("ADMIN");
        String syncUrl = "/api/v1/users/default/sync";
        String tokenApi = "/api/admin/todo/sync-token";

        mvc.perform(get(tokenApi)).andExpect(status().isUnauthorized());
        mvc.perform(get(tokenApi).with(user("reader").roles("USER"))).andExpect(status().isForbidden());
        mvc.perform(get(tokenApi).with(admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tokenConfigured").value(false))
                .andExpect(jsonPath("$.version").value(0));

        // Rotate desktop sync token
        String rotatedBody = mvc.perform(post(tokenApi + "/rotate").with(admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.userId").value("default"))
                .andExpect(jsonPath("$.version").value(0))
                .andReturn().getResponse().getContentAsString();
        String token = JsonPath.read(rotatedBody, "$.token");
        String serverId = JsonPath.read(rotatedBody, "$.serverId");

        // Missing or wrong bearer token -> 401 with WWW-Authenticate
        mvc.perform(get(syncUrl))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string("WWW-Authenticate", "Bearer"));
        mvc.perform(get(syncUrl).header("Authorization", "Bearer wrong-token"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string("WWW-Authenticate", "Bearer"));

        // Empty initial GET returns revision: 0 and data: null
        mvc.perform(get(syncUrl).header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", containsString("no-store")))
                .andExpect(jsonPath("$.schemaVersion").value(1))
                .andExpect(jsonPath("$.serverId").value(serverId))
                .andExpect(jsonPath("$.userId").value("default"))
                .andExpect(jsonPath("$.revision").value(0))
                .andExpect(jsonPath("$.updatedAt").value(nullValue()))
                .andExpect(jsonPath("$.data").value(nullValue()));

        // Desktop writes revision 0 -> 1
        String desktopPayload = """
                {
                  "schemaVersion": 1,
                  "serverId": "%s",
                  "baseRevision": 0,
                  "data": {
                    "groups": [{"id": "g1", "name": "工作", "color": "#4f83bd", "collapsed": false}],
                    "tasks": [{"id": "t1", "text": "桌面创建任务", "done": false, "collapsed": false, "groupId": "g1", "children": []}],
                    "taskPlacement": {"level1": "bottom", "level2": "bottom", "level3": "bottom"}
                  }
                }
                """.formatted(serverId);
        mvc.perform(put(syncUrl).header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON).content(desktopPayload))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.revision").value(1))
                .andExpect(jsonPath("$.data.tasks[0].text").value("桌面创建任务"));

        // Web reads the same snapshot via TODO passcode
        mvc.perform(post("/api/admin/passcodes/todo").with(admin).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"label\":\"Todo\",\"passcode\":\"sync-pass-123\"}"))
                .andExpect(status().isNoContent());
        Cookie todo = mvc.perform(post("/api/todo/unlock").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"passcode\":\"sync-pass-123\"}"))
                .andExpect(status().isNoContent()).andReturn().getResponse().getCookie(PasscodeScope.TODO.cookieName());
        mvc.perform(get(SNAPSHOT).cookie(todo))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.version").value(1))
                .andExpect(jsonPath("$.data.tasks[0].text").value("桌面创建任务"));

        // Web updates version 1 -> 2 (archives version 1 into history)
        String webUpdate = """
                {
                  "schemaVersion": 1,
                  "baseVersion": 1,
                  "data": {
                    "groups": [{"id": "g1", "name": "工作", "color": "#4f83bd", "collapsed": false}],
                    "tasks": [{"id": "t1", "text": "网页修改任务", "done": true, "collapsed": false, "groupId": "g1", "children": []}],
                    "taskPlacement": {"level1": "top", "level2": "bottom", "level3": "bottom"}
                  }
                }
                """;
        mvc.perform(put(SNAPSHOT).cookie(todo).header("X-Blog-Todo", "1")
                        .contentType(MediaType.APPLICATION_JSON).content(webUpdate))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.version").value(2));

        // Desktop tries stale baseRevision 0 -> 409 Conflict
        mvc.perform(put(syncUrl).header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON).content(desktopPayload))
                .andExpect(status().isConflict());

        // History count incremented and token status visible to admin
        mvc.perform(get(tokenApi).with(admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tokenConfigured").value(true))
                .andExpect(jsonPath("$.version").value(2))
                .andExpect(jsonPath("$.historyCount").value(1));

        // Revoking token immediately blocks desktop sync
        mvc.perform(delete(tokenApi).with(admin)).andExpect(status().isNoContent());
        mvc.perform(get(syncUrl).header("Authorization", "Bearer " + token))
                .andExpect(status().isUnauthorized());
    }
}
