package com.quzhijie.server.features.steam;

import com.quzhijie.server.features.passcodes.PasscodeScope;
import com.sun.net.httpserver.HttpServer;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicInteger;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:steamflow;MODE=MySQL;DB_CLOSE_DELAY=-1",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "app.steam.encryption-key=AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA="
})
@Transactional
@Sql("/steam-test.sql")
class SteamFlowTest {
    private static final String STEAM_COOKIE = PasscodeScope.STEAM.cookieName();
    private static final String DIARY_COOKIE = PasscodeScope.DIARY.cookieName();
    private static final String STEAM_ID = "76561198000000001";
    private static final AtomicInteger ELDE_FINAL_CENTS = new AtomicInteger(19900);
    private static final AtomicInteger ELDE_DISCOUNT = new AtomicInteger(33);
    private static final AtomicInteger SUMMARY_CALLS = new AtomicInteger(0);

    private static HttpServer server;

    @DynamicPropertySource
    static void registerUpstream(DynamicPropertyRegistry registry) throws IOException {
        if (server == null) {
            server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            server.createContext("/ISteamUser/ResolveVanityURL/v1/", ex -> reply(ex, """
                    {"response":{"steamid":"76561198000000001","success":1}}
                    """));
            server.createContext("/ISteamUser/GetPlayerSummaries/v2/", ex -> {
                SUMMARY_CALLS.incrementAndGet();
                reply(ex, """
                        {"response":{"players":[{
                          "steamid":"76561198000000001",
                          "personaname":"TestGamer",
                          "avatarfull":"https://avatars.example/test.jpg",
                          "profileurl":"https://steamcommunity.com/id/testgamer/",
                          "personastate":1,
                          "gameid":"1245620",
                          "gameextrainfo":"Elden Ring",
                          "timecreated":1500000000,
                          "communityvisibilitystate":3
                        }]}}
                        """);
            });
            server.createContext("/IPlayerService/GetSteamLevel/v1/", ex -> reply(ex, """
                    {"response":{"player_level":42}}
                    """));
            server.createContext("/IPlayerService/GetOwnedGames/v1/", ex -> reply(ex, """
                    {"response":{"game_count":2,"games":[
                      {"appid":1245620,"name":"Elden Ring","playtime_forever":1200,"playtime_2weeks":180,"rtime_last_played":1730000000},
                      {"appid":570,"name":"Dota 2","playtime_forever":0,"playtime_2weeks":0,"rtime_last_played":0}
                    ]}}
                    """));
            server.createContext("/IPlayerService/GetRecentlyPlayedGames/v1/", ex -> reply(ex, """
                    {"response":{"total_count":1,"games":[
                      {"appid":1245620,"name":"Elden Ring","playtime_forever":1200,"playtime_2weeks":180}
                    ]}}
                    """));
            server.createContext("/api/storesearch/", ex -> reply(ex, """
                    {"total":1,"items":[{
                      "id":1245620,"name":"Elden Ring",
                      "tiny_image":"https://img.example/elden.jpg",
                      "price":{"currency":"CNY","initial":29800,"final":%d}
                    }]}
                    """.formatted(ELDE_FINAL_CENTS.get())));
            server.createContext("/api/featuredcategories", ex -> reply(ex, """
                    {
                      "top_sellers":{"items":[
                        {"id":1245620,"type":0,"name":"Elden Ring","discounted":true,"discount_percent":35,
                         "original_price":29800,"final_price":19370,"currency":"CNY",
                         "windows_available":true,"mac_available":false,"linux_available":false,
                         "header_image":"https://img.example/elden.jpg","discount_expiration":4102444800},
                        {"id":1245620,"type":0,"name":"Elden Ring Duplicate","discounted":true,"discount_percent":35,
                         "original_price":29800,"final_price":19370,"currency":"CNY"},
                        {"id":999999,"type":1,"name":"Bundle Package","discounted":true,"discount_percent":50,
                         "original_price":50000,"final_price":25000,"currency":"CNY"},
                        {"id":570,"type":0,"name":"Dota 2","discounted":false,"discount_percent":0,
                         "original_price":null,"final_price":0,"currency":"CNY",
                         "windows_available":true,"mac_available":true,"linux_available":true}
                      ]},
                      "specials":{"items":[
                        {"id":1245620,"type":0,"name":"Elden Ring","discounted":true,"discount_percent":35,
                         "original_price":29800,"final_price":19370,"currency":"CNY"}
                      ]},
                      "new_releases":{"items":[]}
                    }
                    """));
            server.createContext("/api/appdetails", ex -> {
                String query = ex.getRequestURI().getRawQuery();
                if (query != null && query.contains("filters=price_overview")) {
                    reply(ex, """
                            {
                              "1245620":{"success":true,"data":{"price_overview":{
                                "currency":"CNY","initial":29800,"final":%d,"discount_percent":%d,
                                "initial_formatted":"¥298.00","final_formatted":"¥%.2f"
                              }}},
                              "730":{"success":true,"data":[]},
                              "570":{"success":true,"data":[]}
                            }
                            """.formatted(ELDE_FINAL_CENTS.get(), ELDE_DISCOUNT.get(),
                            ELDE_FINAL_CENTS.get() / 100.0));
                    return;
                }
                if (query != null && query.contains("appids=730")) {
                    reply(ex, """
                            {"730":{"success":true,"data":{
                              "name":"Counter-Strike 2","is_free":true,
                              "header_image":"https://img.example/cs2.jpg",
                              "release_date":{"date":"2012年8月21日"},
                              "platforms":{"windows":true,"mac":false,"linux":true},
                              "short_description":"Free tactical shooter"
                            }}}
                            """);
                    return;
                }
                reply(ex, """
                        {"1245620":{"success":true,"data":{
                          "name":"Elden Ring","is_free":false,
                          "header_image":"https://img.example/elden.jpg",
                          "price_overview":{
                            "currency":"CNY","initial":29800,"final":%d,"discount_percent":%d,
                            "initial_formatted":"¥298.00","final_formatted":"¥%.2f"
                          },
                          "release_date":{"date":"2022年2月25日"},
                          "platforms":{"windows":true,"mac":false,"linux":false},
                          "short_description":"Action RPG",
                          "metacritic":{"score":96}
                        }}}
                        """.formatted(ELDE_FINAL_CENTS.get(), ELDE_DISCOUNT.get(),
                        ELDE_FINAL_CENTS.get() / 100.0));
            });
            server.createContext("/games/lookup/v1", ex -> reply(ex, """
                    {"found":true,"game":{"id":"itad-elden-uuid","title":"Elden Ring","slug":"elden-ring"}}
                    """));
            server.createContext("/games/overview/v2", ex -> reply(ex, """
                    {"prices":[{"id":"itad-elden-uuid","lowest":{"price":{"amount":149.0,"amountInt":14900,"currency":"CNY"}}}]}
                    """));
            server.start();
        }
        String base = "http://127.0.0.1:" + server.getAddress().getPort();
        registry.add("app.steam.api-base-url", () -> base);
        registry.add("app.steam.store-base-url", () -> base);
        registry.add("app.steam.itad-base-url", () -> base);
    }

    @AfterAll
    static void stopServer() {
        if (server != null) {
            server.stop(0);
            server = null;
        }
    }

    @Test
    void fullSteamAdminPasscodeAccountSearchAndWatchlistFlow(
            @Autowired WebApplicationContext context,
            @Autowired JdbcTemplate jdbc) throws Exception {
        SUMMARY_CALLS.set(0);
        ELDE_FINAL_CENTS.set(19900);
        ELDE_DISCOUNT.set(33);

        MockMvc mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        var admin = user("writer").roles("ADMIN");
        var editor = user("guest").roles("EDITOR");

        // 1. Admin config authorization & encryption
        mvc.perform(get("/api/admin/steam/config")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/admin/steam/config").with(editor)).andExpect(status().isForbidden());

        String configDraft = """
                {
                  "enabled": true,
                  "accountInput": "https://steamcommunity.com/id/testgamer",
                  "defaultRegion": "CN",
                  "proxyUrl": "",
                  "apiKey": "secret-steam-web-key",
                  "clearApiKey": false,
                  "itadApiKey": "secret-itad-key",
                  "clearItadApiKey": false,
                  "revision": 0
                }
                """;
        mvc.perform(put("/api/admin/steam/config").with(admin)
                        .contentType(MediaType.APPLICATION_JSON).content(configDraft))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.steamId").value(STEAM_ID))
                .andExpect(jsonPath("$.apiKeySource").value("DATABASE"))
                .andExpect(jsonPath("$.itadKeySource").value("DATABASE"))
                .andExpect(jsonPath("$.apiKey").doesNotHaveJsonPath())
                .andExpect(jsonPath("$.encryptedApiKey").doesNotHaveJsonPath())
                .andExpect(jsonPath("$.itadApiKey").doesNotHaveJsonPath())
                .andExpect(jsonPath("$.revision").value(1));

        String encApi = jdbc.queryForObject("SELECT encrypted_api_key FROM steam_settings WHERE id = 1", String.class);
        assertNotNull(encApi);
        assertFalse(encApi.contains("secret-steam-web-key"));

        mvc.perform(post("/api/admin/steam/test").with(admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.storeReachable").value(true))
                .andExpect(jsonPath("$.accountReachable").value(true))
                .andExpect(jsonPath("$.personaName").value("TestGamer"))
                .andExpect(jsonPath("$.itadReachable").value(true));

        // 2. Passcode isolation
        mvc.perform(get("/api/steam/account")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/steam/featured")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/steam/watchlist")).andExpect(status().isUnauthorized());

        mvc.perform(post("/api/admin/passcodes/diary").with(admin).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"label\":\"Diary\",\"passcode\":\"diary-pass\"}"))
                .andExpect(status().isNoContent());
        mvc.perform(post("/api/admin/passcodes/steam").with(admin).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"label\":\"Steam\",\"passcode\":\"steam-pass\",\"validityHours\":6}"))
                .andExpect(status().isNoContent());

        Cookie diary = mvc.perform(post("/api/diary/unlock").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"passcode\":\"diary-pass\"}"))
                .andExpect(status().isNoContent()).andReturn().getResponse().getCookie(DIARY_COOKIE);
        mvc.perform(get("/api/steam/account").cookie(diary)).andExpect(status().isUnauthorized());

        Cookie steamCookie = mvc.perform(post("/api/steam/unlock").secure(true).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"passcode\":\"steam-pass\"}"))
                .andExpect(status().isNoContent())
                .andExpect(header().string("Set-Cookie", containsString("Path=/api/steam")))
                .andExpect(header().string("Set-Cookie", containsString("HttpOnly")))
                .andExpect(header().string("Set-Cookie", containsString("SameSite=Strict")))
                .andReturn().getResponse().getCookie(STEAM_COOKIE);

        // 3. Write guard header check
        mvc.perform(post("/api/steam/watchlist").cookie(steamCookie)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"appId\":1245620}"))
                .andExpect(status().isForbidden());

        // 4. Account overview + cache hit + force refresh (without bumping settings revision)
        int callsBefore = SUMMARY_CALLS.get();
        mvc.perform(get("/api/steam/account").cookie(steamCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.configured").value(true))
                .andExpect(jsonPath("$.profile.personaName").value("TestGamer"))
                .andExpect(jsonPath("$.profile.steamLevel").value(42))
                .andExpect(jsonPath("$.stats.totalGames").value(2))
                .andExpect(jsonPath("$.stats.unplayedGames").value(1));
        assertEquals(callsBefore + 1, SUMMARY_CALLS.get());

        // Second call uses cache
        mvc.perform(get("/api/steam/account").cookie(steamCookie))
                .andExpect(status().isOk());
        assertEquals(callsBefore + 1, SUMMARY_CALLS.get());

        // Cache update must NOT bump admin settings revision
        mvc.perform(get("/api/admin/steam/config").with(admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.revision").value(1));

        // 5. Featured catalog deduplication, bundle filtering, free game & owned linkage
        mvc.perform(get("/api/steam/featured").cookie(steamCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.region").value("CN"))
                .andExpect(jsonPath("$.topSellers.length()").value(2))
                .andExpect(jsonPath("$.topSellers[0].appId").value(1245620))
                .andExpect(jsonPath("$.topSellers[0].owned").value(true))
                .andExpect(jsonPath("$.topSellers[0].ownedPlaytimeMinutes").value(1200))
                .andExpect(jsonPath("$.topSellers[1].appId").value(570))
                .andExpect(jsonPath("$.topSellers[1].isFree").value(true))
                .andExpect(jsonPath("$.specials.length()").value(1));

        // 6. Search & store URL lookup linked with owned playtime
        mvc.perform(get("/api/steam/search").param("q", "Elden Ring").cookie(steamCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].appId").value(1245620))
                .andExpect(jsonPath("$.items[0].owned").value(true))
                .andExpect(jsonPath("$.items[0].ownedPlaytimeMinutes").value(1200))
                .andExpect(jsonPath("$.items[0].historyLowCents").value(14900));

        mvc.perform(get("/api/steam/search")
                        .param("q", "https://store.steampowered.com/app/1245620/ELDEN_RING/")
                        .cookie(steamCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].metacriticScore").value(96))
                .andExpect(jsonPath("$.items[0].discountPercent").value(33));

        // 6. Add watchlist (paid + free game returning "data": [] on batch refresh)
        mvc.perform(post("/api/steam/watchlist").cookie(steamCookie).header("X-Blog-Steam", "1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"appId\":1245620,\"region\":\"CN\",\"targetCents\":15000,\"note\":\"等史低\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.targetReached").value(false))
                .andExpect(jsonPath("$.lowestCents").value(19900))
                .andExpect(jsonPath("$.historyLowCents").value(14900));

        mvc.perform(post("/api/steam/watchlist").cookie(steamCookie).header("X-Blog-Steam", "1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"appId\":730,\"region\":\"CN\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.isFree").value(true));

        // Price drops to ¥149.00 -> meets target AND history low
        ELDE_FINAL_CENTS.set(14900);
        ELDE_DISCOUNT.set(50);
        mvc.perform(post("/api/steam/watchlist/refresh").cookie(steamCookie).header("X-Blog-Steam", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(2))
                .andExpect(jsonPath("$.updated").value(2))
                .andExpect(jsonPath("$.failed").value(0));

        mvc.perform(get("/api/steam/watchlist").cookie(steamCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.appId==1245620)].lowestCents").value(14900))
                .andExpect(jsonPath("$[?(@.appId==1245620)].targetReached").value(true))
                .andExpect(jsonPath("$[?(@.appId==1245620)].atHistoryLow").value(true));

        // Update target/note & delete
        mvc.perform(patch("/api/steam/watchlist/1245620").cookie(steamCookie).header("X-Blog-Steam", "1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"note\":\"夏促可买\",\"clearTarget\":true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.note").value("夏促可买"))
                .andExpect(jsonPath("$.targetCents").doesNotExist());

        mvc.perform(delete("/api/steam/watchlist/730").cookie(steamCookie).header("X-Blog-Steam", "1"))
                .andExpect(status().isNoContent());
        mvc.perform(delete("/api/steam/watchlist/730").cookie(steamCookie).header("X-Blog-Steam", "1"))
                .andExpect(status().isNotFound());
    }

    private static void reply(com.sun.net.httpserver.HttpExchange exchange, String json) throws IOException {
        byte[] bytes = json.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");
        exchange.sendResponseHeaders(200, bytes.length);
        try (var out = exchange.getResponseBody()) {
            out.write(bytes);
        }
    }
}
