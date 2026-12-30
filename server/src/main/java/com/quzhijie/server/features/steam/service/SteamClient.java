package com.quzhijie.server.features.steam.service;

import com.quzhijie.server.features.steam.dto.SteamDtos;
import jakarta.annotation.PreDestroy;
import org.apache.hc.client5.http.classic.methods.HttpGet;
import org.apache.hc.client5.http.classic.methods.HttpPost;
import org.apache.hc.client5.http.classic.methods.HttpUriRequestBase;
import org.apache.hc.client5.http.config.ConnectionConfig;
import org.apache.hc.client5.http.config.RequestConfig;
import org.apache.hc.client5.http.impl.classic.CloseableHttpClient;
import org.apache.hc.client5.http.impl.classic.HttpClients;
import org.apache.hc.client5.http.impl.io.PoolingHttpClientConnectionManagerBuilder;
import org.apache.hc.core5.http.ContentType;
import org.apache.hc.core5.http.HttpEntity;
import org.apache.hc.core5.http.HttpHost;
import org.apache.hc.core5.http.io.entity.StringEntity;
import org.apache.hc.core5.util.Timeout;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class SteamClient {
    private static final Logger log = LoggerFactory.getLogger(SteamClient.class);
    private static final int MAX_BODY_BYTES = 8 * 1024 * 1024;
    private static final int BATCH_SIZE = 25;
    private static final int MAX_FEATURED_ITEMS = 12;
    private static final int MAX_ITAD_CACHE = 2000;
    private static final ZoneId SHANGHAI_ZONE = ZoneId.of("Asia/Shanghai");
    private static final DateTimeFormatter DISCOUNT_DATE_FORMAT = DateTimeFormatter.ofPattern("MM-dd");
    private static final Timeout CONNECT_TIMEOUT = Timeout.ofSeconds(6);
    private static final Timeout RESPONSE_TIMEOUT = Timeout.ofSeconds(10);
    private static final String USER_AGENT = "BlogSteamCompanion/1.0";
    private static final String AGE_GATE_COOKIE =
            "birthtime=0; mature_content=1; lastagecheckage=1-January-1990; wants_mature_content=1";

    private final ObjectMapper objectMapper;
    private final String apiBaseUrl;
    private final String storeBaseUrl;
    private final String itadBaseUrl;
    private final Map<Long, String> itadIdCache = new ConcurrentHashMap<>();
    private final CloseableHttpClient httpClient;

    public SteamClient(ObjectMapper objectMapper,
                       @Value("${app.steam.api-base-url:https://api.steampowered.com}") String apiBaseUrl,
                       @Value("${app.steam.store-base-url:https://store.steampowered.com}") String storeBaseUrl,
                       @Value("${app.steam.itad-base-url:https://api.isthereanydeal.com}") String itadBaseUrl) {
        this.objectMapper = objectMapper;
        this.apiBaseUrl = stripTrailingSlash(apiBaseUrl);
        this.storeBaseUrl = stripTrailingSlash(storeBaseUrl);
        this.itadBaseUrl = stripTrailingSlash(itadBaseUrl);
        this.httpClient = HttpClients.custom()
                .setConnectionManager(PoolingHttpClientConnectionManagerBuilder.create()
                        .setMaxConnTotal(24)
                        .setMaxConnPerRoute(12)
                        .setDefaultConnectionConfig(ConnectionConfig.custom()
                                .setConnectTimeout(CONNECT_TIMEOUT)
                                .setSocketTimeout(RESPONSE_TIMEOUT)
                                .build())
                        .build())
                .setDefaultRequestConfig(RequestConfig.custom()
                        .setConnectionRequestTimeout(CONNECT_TIMEOUT)
                        .setResponseTimeout(RESPONSE_TIMEOUT)
                        .build())
                .disableCookieManagement()
                .disableAuthCaching()
                .build();
    }

    @PreDestroy
    public void close() {
        try {
            httpClient.close();
        } catch (IOException ignored) {
        }
    }

    public String resolveVanityUrl(String vanity, String apiKey, String proxyUrl) {
        String url = apiBaseUrl + "/ISteamUser/ResolveVanityURL/v1/?key=" + enc(apiKey)
                + "&vanityurl=" + enc(vanity);
        JsonNode root = getJson(url, false, proxyUrl);
        JsonNode response = root.path("response");
        if (response.path("success").asInt(0) == 1) {
            String steamId = response.path("steamid").asText("").trim();
            if (!steamId.isEmpty()) return steamId;
        }
        String message = response.path("message").asText("").trim();
        throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                message.isEmpty() ? "未找到对应的 Steam 自定义账号，请检查 ID 或改填 17 位 SteamID" : "Steam 解析失败：" + message);
    }

    public SteamDtos.PlayerProfile fetchPlayerSummary(String steamId, String apiKey, String proxyUrl) {
        String url = apiBaseUrl + "/ISteamUser/GetPlayerSummaries/v2/?key=" + enc(apiKey)
                + "&steamids=" + enc(steamId);
        JsonNode root = getJson(url, false, proxyUrl);
        JsonNode players = root.path("response").path("players");
        if (!players.isArray() || players.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "未找到该 SteamID 对应的用户资料");
        }
        JsonNode p = players.get(0);
        int state = p.path("personastate").asInt(0);
        String gameId = p.path("gameid").asText("").trim();
        String gameName = p.path("gameextrainfo").asText("").trim();
        long timeCreated = p.path("timecreated").asLong(0);
        int visibility = p.path("communityvisibilitystate").asInt(1);
        Integer level = fetchSteamLevelSafe(steamId, apiKey, proxyUrl);
        String avatar = firstNonEmpty(
                p.path("avatarfull").asText(""),
                p.path("avatarmedium").asText(""),
                p.path("avatar").asText(""));
        String profileUrl = firstNonEmpty(
                p.path("profileurl").asText(""),
                "https://steamcommunity.com/profiles/" + steamId + "/");
        return new SteamDtos.PlayerProfile(
                p.path("steamid").asText(steamId),
                p.path("personaname").asText(steamId),
                avatar,
                profileUrl,
                state,
                personaStateLabel(state, !gameName.isEmpty()),
                gameId.isEmpty() ? null : gameId,
                gameName.isEmpty() ? null : gameName,
                level,
                timeCreated > 0 ? Instant.ofEpochSecond(timeCreated) : null,
                visibility == 3
        );
    }

    private Integer fetchSteamLevelSafe(String steamId, String apiKey, String proxyUrl) {
        try {
            String url = apiBaseUrl + "/IPlayerService/GetSteamLevel/v1/?key=" + enc(apiKey)
                    + "&steamid=" + enc(steamId);
            JsonNode levelNode = getJson(url, false, proxyUrl).path("response").path("player_level");
            return levelNode.isNumber() ? levelNode.asInt() : null;
        } catch (RuntimeException ignored) {
            return null;
        }
    }

    public OwnedLibrary fetchOwnedGames(String steamId, String apiKey, String proxyUrl) {
        String url = apiBaseUrl + "/IPlayerService/GetOwnedGames/v1/?key=" + enc(apiKey)
                + "&steamid=" + enc(steamId)
                + "&include_appinfo=1&include_played_free_games=1";
        JsonNode response = getJson(url, false, proxyUrl).path("response");
        if (!response.isObject() || (!response.has("games") && !response.has("game_count"))) {
            return new OwnedLibrary(false, 0, List.of());
        }
        int totalCount = response.path("game_count").asInt(0);
        JsonNode gamesNode = response.path("games");
        if (!gamesNode.isArray()) {
            return new OwnedLibrary(true, totalCount, List.of());
        }
        List<SteamDtos.OwnedGameItem> items = new ArrayList<>();
        for (JsonNode g : gamesNode) {
            long appId = g.path("appid").asLong(0);
            if (appId <= 0) continue;
            long lastPlayed = g.path("rtime_last_played").asLong(0);
            items.add(new SteamDtos.OwnedGameItem(
                    appId,
                    g.path("name").asText("App " + appId),
                    headerImageUrl(appId),
                    Math.max(0, g.path("playtime_forever").asInt(0)),
                    Math.max(0, g.path("playtime_2weeks").asInt(0)),
                    lastPlayed > 0 ? Instant.ofEpochSecond(lastPlayed) : null,
                    storeUrl(appId)
            ));
        }
        return new OwnedLibrary(true, Math.max(totalCount, items.size()), items);
    }

    public List<SteamDtos.OwnedGameItem> fetchRecentlyPlayed(String steamId, String apiKey, String proxyUrl) {
        try {
            String url = apiBaseUrl + "/IPlayerService/GetRecentlyPlayedGames/v1/?key=" + enc(apiKey)
                    + "&steamid=" + enc(steamId) + "&count=8";
            JsonNode gamesNode = getJson(url, false, proxyUrl).path("response").path("games");
            if (!gamesNode.isArray()) return List.of();
            List<SteamDtos.OwnedGameItem> items = new ArrayList<>();
            for (JsonNode g : gamesNode) {
                long appId = g.path("appid").asLong(0);
                if (appId <= 0) continue;
                items.add(new SteamDtos.OwnedGameItem(
                        appId,
                        g.path("name").asText("App " + appId),
                        headerImageUrl(appId),
                        Math.max(0, g.path("playtime_forever").asInt(0)),
                        Math.max(0, g.path("playtime_2weeks").asInt(0)),
                        null,
                        storeUrl(appId)
                ));
            }
            return items;
        } catch (RuntimeException ignored) {
            return List.of();
        }
    }

    public List<SearchHit> searchStore(String term, String region, String proxyUrl) {
        String url = storeBaseUrl + "/api/storesearch/?term=" + enc(term)
                + "&l=schinese&cc=" + enc(region);
        JsonNode items = getJson(url, true, proxyUrl).path("items");
        if (!items.isArray()) return List.of();
        List<SearchHit> result = new ArrayList<>();
        for (JsonNode node : items) {
            if (result.size() >= 12) break;
            long appId = node.path("id").asLong(0);
            if (appId <= 0) continue;
            String name = node.path("name").asText("App " + appId);
            String tinyImage = firstNonEmpty(node.path("tiny_image").asText(""), headerImageUrl(appId));
            JsonNode priceNode = node.path("price");
            SteamDtos.PriceSnapshot price = null;
            if (priceNode.isObject()) {
                int initial = priceNode.path("initial").asInt(0);
                int finalCents = priceNode.path("final").asInt(initial);
                int discount = initial > finalCents && initial > 0
                        ? (int) Math.round((1.0 - (double) finalCents / initial) * 100.0)
                        : 0;
                String currency = firstNonEmpty(priceNode.path("currency").asText(""),
                        SteamDtos.currencyForRegion(region));
                price = new SteamDtos.PriceSnapshot(true, currency, false,
                        initial, finalCents, discount,
                        SteamDtos.formatCents(initial, currency),
                        SteamDtos.formatCents(finalCents, currency));
            }
            result.add(new SearchHit(appId, name, tinyImage, price));
        }
        return result;
    }

    public RawFeaturedCatalog fetchFeaturedCategories(String region, String proxyUrl) {
        String url = storeBaseUrl + "/api/featuredcategories?cc=" + enc(region) + "&l=schinese";
        JsonNode root = getJson(url, true, proxyUrl);
        return new RawFeaturedCatalog(
                parseFeaturedItems(root.path("top_sellers").path("items"), region),
                parseFeaturedItems(root.path("specials").path("items"), region),
                parseFeaturedItems(root.path("new_releases").path("items"), region)
        );
    }

    private List<FeaturedItem> parseFeaturedItems(JsonNode itemsNode, String region) {
        if (!itemsNode.isArray()) return List.of();
        List<FeaturedItem> result = new ArrayList<>();
        Set<Long> seen = new LinkedHashSet<>();
        long nowEpoch = Instant.now().getEpochSecond();
        String defaultCurrency = SteamDtos.currencyForRegion(region);

        for (JsonNode node : itemsNode) {
            if (result.size() >= MAX_FEATURED_ITEMS) break;
            if (node.path("type").asInt(-1) != 0) continue;
            long appId = node.path("id").asLong(0);
            if (appId <= 0 || !seen.add(appId)) continue;

            String name = node.path("name").asText("App " + appId);
            String headerImage = firstNonEmpty(
                    node.path("header_image").asText(""),
                    node.path("large_capsule_image").asText(""),
                    headerImageUrl(appId));

            List<String> platforms = new ArrayList<>();
            JsonNode platObj = node.path("platforms");
            if (node.path("windows_available").asBoolean(false) || platObj.path("windows").asBoolean(false)) {
                platforms.add("Windows");
            }
            if (node.path("mac_available").asBoolean(false) || platObj.path("mac").asBoolean(false)) {
                platforms.add("macOS");
            }
            if (node.path("linux_available").asBoolean(false) || platObj.path("linux").asBoolean(false)) {
                platforms.add("Linux");
            }

            String currency = firstNonEmpty(node.path("currency").asText(""), defaultCurrency);
            int discount = Math.max(0, node.path("discount_percent").asInt(0));
            JsonNode originalNode = node.path("original_price");
            JsonNode finalNode = node.path("final_price");
            Integer originalPrice = originalNode.isNumber() ? originalNode.asInt() : null;
            int finalPrice = finalNode.isNumber() ? Math.max(0, finalNode.asInt()) : 0;

            SteamDtos.PriceSnapshot price;
            if (finalPrice == 0 && (originalPrice == null || originalPrice == 0) && discount == 0) {
                price = new SteamDtos.PriceSnapshot(true, currency, true, 0, 0, 0, "免费", "免费开玩");
            } else {
                int initialCents = originalPrice != null && originalPrice >= 0 ? originalPrice : finalPrice;
                price = new SteamDtos.PriceSnapshot(
                        true,
                        currency,
                        false,
                        initialCents,
                        finalPrice,
                        discount,
                        SteamDtos.formatCents(initialCents, currency),
                        SteamDtos.formatCents(finalPrice, currency)
                );
            }

            String discountLabel = "";
            long expEpoch = node.path("discount_expiration").asLong(0);
            if (discount > 0 && expEpoch > nowEpoch) {
                discountLabel = "优惠至 " + DISCOUNT_DATE_FORMAT.format(
                        Instant.ofEpochSecond(expEpoch).atZone(SHANGHAI_ZONE));
            }

            result.add(new FeaturedItem(appId, name, headerImage, price, platforms, discountLabel));
        }
        return result;
    }

    public AppDetail fetchAppDetail(long appId, String region, String proxyUrl) {
        String url = storeBaseUrl + "/api/appdetails?appids=" + appId
                + "&cc=" + enc(region) + "&l=schinese";
        JsonNode appNode = getJson(url, true, proxyUrl).path(String.valueOf(appId));
        if (!appNode.isObject() || !appNode.path("success").asBoolean(false)) {
            return null;
        }
        JsonNode data = appNode.path("data");
        if (!data.isObject()) return null;

        boolean isFree = data.path("is_free").asBoolean(false);
        SteamDtos.PriceSnapshot price = parsePriceOverview(data.path("price_overview"), isFree, region);
        List<String> platforms = new ArrayList<>();
        JsonNode platNode = data.path("platforms");
        if (platNode.path("windows").asBoolean(false)) platforms.add("Windows");
        if (platNode.path("mac").asBoolean(false)) platforms.add("macOS");
        if (platNode.path("linux").asBoolean(false)) platforms.add("Linux");

        JsonNode scoreNode = data.path("metacritic").path("score");
        Integer metacritic = scoreNode.isNumber() ? scoreNode.asInt() : null;
        String releaseDate = data.path("release_date").path("date").asText("").trim();
        String shortDesc = data.path("short_description").asText("").trim();
        String headerImage = firstNonEmpty(data.path("header_image").asText(""), headerImageUrl(appId));
        return new AppDetail(
                appId,
                data.path("name").asText("App " + appId),
                headerImage,
                isFree,
                price,
                releaseDate,
                platforms,
                shortDesc,
                metacritic
        );
    }

    public Map<Long, SteamDtos.PriceSnapshot> fetchBatchPriceOverviews(List<Long> appIds,
                                                                       String region,
                                                                       String proxyUrl) {
        if (appIds == null || appIds.isEmpty()) return Map.of();
        List<Long> uniqueIds = new ArrayList<>(new LinkedHashSet<>(appIds));
        Map<Long, SteamDtos.PriceSnapshot> prices = new LinkedHashMap<>();
        for (int start = 0; start < uniqueIds.size(); start += BATCH_SIZE) {
            List<Long> chunk = uniqueIds.subList(start, Math.min(uniqueIds.size(), start + BATCH_SIZE));
            String joined = String.join(",", chunk.stream().map(String::valueOf).toList());
            String url = storeBaseUrl + "/api/appdetails?appids=" + joined
                    + "&filters=price_overview&cc=" + enc(region);
            JsonNode root = getJson(url, true, proxyUrl);
            for (Long appId : chunk) {
                JsonNode appNode = root.path(String.valueOf(appId));
                if (!appNode.isObject() || !appNode.path("success").asBoolean(false)) continue;
                JsonNode dataNode = appNode.path("data");
                // Steam returns "data": [] for free-to-play or unpriced apps; guard with isObject().
                if (dataNode == null || !dataNode.isObject()) {
                    prices.put(appId, new SteamDtos.PriceSnapshot(
                            false, SteamDtos.currencyForRegion(region), false,
                            null, null, 0, "", ""));
                    continue;
                }
                prices.put(appId, parsePriceOverview(dataNode.path("price_overview"), false, region));
            }
        }
        return prices;
    }

    public Map<Long, SteamDtos.HistoryLowSnapshot> fetchItadHistoricalLows(List<Long> appIds,
                                                                           String region,
                                                                           String itadApiKey,
                                                                           String proxyUrl) {
        if (itadApiKey == null || itadApiKey.isBlank() || appIds == null || appIds.isEmpty()) {
            return Map.of();
        }
        try {
            Map<Long, String> appToItad = new LinkedHashMap<>();
            Map<String, Long> itadToApp = new LinkedHashMap<>();
            for (Long appId : new LinkedHashSet<>(appIds)) {
                String cached = itadIdCache.get(appId);
                if (cached == null) {
                    String lookupUrl = itadBaseUrl + "/games/lookup/v1?appid=" + appId + "&key=" + enc(itadApiKey);
                    JsonNode lookup = getJson(lookupUrl, false, proxyUrl);
                    if (lookup.path("found").asBoolean(false)) {
                        String uuid = lookup.path("game").path("id").asText("").trim();
                        if (!uuid.isEmpty()) {
                            if (itadIdCache.size() >= MAX_ITAD_CACHE) itadIdCache.clear();
                            itadIdCache.put(appId, uuid);
                            cached = uuid;
                        }
                    }
                }
                if (cached != null && !cached.isEmpty()) {
                    appToItad.put(appId, cached);
                    itadToApp.put(cached, appId);
                }
            }
            if (appToItad.isEmpty()) return Map.of();

            String overviewUrl = itadBaseUrl + "/games/overview/v2?country=" + enc(region)
                    + "&shops=61&key=" + enc(itadApiKey);
            String payload = objectMapper.writeValueAsString(new ArrayList<>(appToItad.values()));
            JsonNode overview = postJson(overviewUrl, payload, proxyUrl);
            JsonNode pricesNode = overview.path("prices");
            if (!pricesNode.isArray()) return Map.of();

            Map<Long, SteamDtos.HistoryLowSnapshot> result = new LinkedHashMap<>();
            for (JsonNode entry : pricesNode) {
                String uuid = entry.path("id").asText("").trim();
                Long appId = itadToApp.get(uuid);
                if (appId == null) continue;
                JsonNode lowestPrice = entry.path("lowest").path("price");
                if (!lowestPrice.isObject()) continue;
                Integer cents = null;
                if (lowestPrice.path("amountInt").isNumber()) {
                    cents = lowestPrice.path("amountInt").asInt();
                } else if (lowestPrice.path("amount").isNumber()) {
                    cents = (int) Math.round(lowestPrice.path("amount").asDouble() * 100.0);
                }
                if (cents != null && cents >= 0) {
                    String currency = firstNonEmpty(lowestPrice.path("currency").asText(""),
                            SteamDtos.currencyForRegion(region));
                    result.put(appId, new SteamDtos.HistoryLowSnapshot(cents, currency));
                }
            }
            return result;
        } catch (RuntimeException failure) {
            log.debug("ITAD historical low lookup skipped: {}", failure.getMessage());
            return Map.of();
        }
    }

    public boolean probeItad(String itadApiKey, String proxyUrl) {
        String lookupUrl = itadBaseUrl + "/games/lookup/v1?appid=570&key=" + enc(itadApiKey);
        JsonNode root = getJson(lookupUrl, false, proxyUrl);
        return root.isObject() && root.has("found");
    }

    public static SteamDtos.AccountStats computeStats(boolean libraryPublic,
                                                      int reportedTotal,
                                                      List<SteamDtos.OwnedGameItem> ownedGames,
                                                      List<SteamDtos.OwnedGameItem> recentGames) {
        if (!libraryPublic) {
            return new SteamDtos.AccountStats(0, 0, 0, 0.0, 0.0, 0.0, false);
        }
        int totalGames = Math.max(reportedTotal, ownedGames.size());
        int played = 0;
        long totalMinutes = 0;
        long recentMinutes = 0;
        for (SteamDtos.OwnedGameItem item : ownedGames) {
            if (item.playtimeForeverMinutes() > 0) played++;
            totalMinutes += item.playtimeForeverMinutes();
            recentMinutes += item.playtime2WeeksMinutes();
        }
        if (recentMinutes == 0 && recentGames != null) {
            for (SteamDtos.OwnedGameItem item : recentGames) {
                recentMinutes += item.playtime2WeeksMinutes();
            }
        }
        int unplayed = Math.max(0, totalGames - played);
        double unplayedPercent = totalGames > 0 ? roundOneDecimal(unplayed * 100.0 / totalGames) : 0.0;
        return new SteamDtos.AccountStats(
                totalGames,
                played,
                unplayed,
                unplayedPercent,
                roundOneDecimal(totalMinutes / 60.0),
                roundOneDecimal(recentMinutes / 60.0),
                true
        );
    }

    public static List<SteamDtos.OwnedGameItem> fallbackRecentGames(List<SteamDtos.OwnedGameItem> ownedGames) {
        if (ownedGames == null || ownedGames.isEmpty()) return List.of();
        List<SteamDtos.OwnedGameItem> copy = new ArrayList<>(ownedGames);
        copy.sort(Comparator
                .comparingInt(SteamDtos.OwnedGameItem::playtime2WeeksMinutes).reversed()
                .thenComparing(SteamDtos.OwnedGameItem::lastPlayedAt,
                        Comparator.nullsLast(Comparator.reverseOrder()))
                .thenComparingInt(SteamDtos.OwnedGameItem::playtimeForeverMinutes).reversed());
        return copy.stream()
                .filter(g -> g.playtime2WeeksMinutes() > 0 || g.lastPlayedAt() != null || g.playtimeForeverMinutes() > 0)
                .limit(8)
                .toList();
    }

    public static List<SteamDtos.OwnedGameItem> topPlayedGames(List<SteamDtos.OwnedGameItem> ownedGames) {
        if (ownedGames == null || ownedGames.isEmpty()) return List.of();
        return ownedGames.stream()
                .sorted(Comparator.comparingInt(SteamDtos.OwnedGameItem::playtimeForeverMinutes).reversed()
                        .thenComparing(SteamDtos.OwnedGameItem::name))
                .limit(12)
                .toList();
    }

    public static String headerImageUrl(long appId) {
        return "https://shared.akamai.steamstatic.com/store_item_assets/steam/apps/" + appId + "/header.jpg";
    }

    public static String storeUrl(long appId) {
        return "https://store.steampowered.com/app/" + appId + "/";
    }

    private SteamDtos.PriceSnapshot parsePriceOverview(JsonNode overview, boolean isFree, String region) {
        String defaultCurrency = SteamDtos.currencyForRegion(region);
        if (isFree) {
            return new SteamDtos.PriceSnapshot(true, defaultCurrency, true, 0, 0, 0, "免费", "免费开玩");
        }
        if (overview == null || !overview.isObject() || overview.isEmpty()) {
            return new SteamDtos.PriceSnapshot(false, defaultCurrency, false, null, null, 0, "", "");
        }
        String currency = firstNonEmpty(overview.path("currency").asText(""), defaultCurrency);
        int initial = overview.path("initial").asInt(0);
        int finalCents = overview.path("final").asInt(initial);
        int discount = Math.max(0, overview.path("discount_percent").asInt(0));
        String initialFormatted = firstNonEmpty(overview.path("initial_formatted").asText(""),
                SteamDtos.formatCents(initial, currency));
        String finalFormatted = firstNonEmpty(overview.path("final_formatted").asText(""),
                SteamDtos.formatCents(finalCents, currency));
        return new SteamDtos.PriceSnapshot(true, currency, false, initial, finalCents, discount,
                initialFormatted, finalFormatted);
    }

    private JsonNode getJson(String url, boolean storeRequest, String proxyUrl) {
        HttpGet request = new HttpGet(url);
        request.setHeader("User-Agent", USER_AGENT);
        request.setHeader("Accept", "application/json");
        if (storeRequest) {
            request.setHeader("Accept-Language", "zh-CN,zh;q=0.9,en;q=0.8");
            request.setHeader("Cookie", AGE_GATE_COOKIE);
        }
        applyProxy(request, proxyUrl);
        return executeJson(request);
    }

    private JsonNode postJson(String url, String jsonBody, String proxyUrl) {
        HttpPost request = new HttpPost(url);
        request.setHeader("User-Agent", USER_AGENT);
        request.setHeader("Accept", "application/json");
        request.setEntity(new StringEntity(jsonBody, ContentType.APPLICATION_JSON));
        applyProxy(request, proxyUrl);
        return executeJson(request);
    }

    private void applyProxy(HttpUriRequestBase request, String proxyUrl) {
        if (proxyUrl == null || proxyUrl.isBlank()) return;
        try {
            request.setConfig(RequestConfig.custom()
                    .setConnectionRequestTimeout(CONNECT_TIMEOUT)
                    .setResponseTimeout(RESPONSE_TIMEOUT)
                    .setProxy(HttpHost.create(proxyUrl.trim()))
                    .build());
        } catch (Exception invalid) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "HTTP 代理地址格式无效");
        }
    }

    private JsonNode executeJson(HttpUriRequestBase request) {
        try {
            return httpClient.execute(request, response -> {
                int status = response.getCode();
                if (status == 429) {
                    throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS, "Steam 接口请求过于频繁，请稍后重试");
                }
                if (status == 401 || status == 403) {
                    throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                            "上游接口拒绝访问（HTTP " + status + "），请检查 API Key 或隐私设置");
                }
                if (status < 200 || status >= 300) {
                    throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                            "上游 Steam 接口返回异常（HTTP " + status + "）");
                }
                HttpEntity entity = response.getEntity();
                if (entity == null) {
                    throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Steam 接口返回空响应");
                }
                byte[] body = readLimited(entity);
                return objectMapper.readTree(body);
            });
        } catch (ResponseStatusException pass) {
            throw pass;
        } catch (IOException network) {
            log.warn("Steam request failed: {} -> {}", request.getRequestUri(), network.getMessage());
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                    "连接 Steam 服务超时或失败，可在后台配置 HTTP 代理后重试");
        } catch (RuntimeException parse) {
            log.warn("Steam response parse failed: {} -> {}", request.getRequestUri(), parse.getMessage());
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "解析 Steam 接口响应失败");
        }
    }

    private byte[] readLimited(HttpEntity entity) throws IOException {
        try (var input = entity.getContent(); var output = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[8192];
            int read;
            int total = 0;
            while ((read = input.read(buffer)) != -1) {
                total += read;
                if (total > MAX_BODY_BYTES) {
                    throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Steam 接口响应体积超出限制");
                }
                output.write(buffer, 0, read);
            }
            return output.toByteArray();
        }
    }

    private static String personaStateLabel(int state, boolean inGame) {
        if (inGame) return "游戏中";
        return switch (state) {
            case 1 -> "在线";
            case 2 -> "忙碌";
            case 3 -> "离开";
            case 4 -> "打盹";
            case 5 -> "想交易";
            case 6 -> "想玩游戏";
            default -> "离线";
        };
    }

    private static String enc(String value) {
        return URLEncoder.encode(value == null ? "" : value, StandardCharsets.UTF_8);
    }

    private static String stripTrailingSlash(String url) {
        return url == null ? "" : url.trim().replaceAll("/+$", "");
    }

    private static String firstNonEmpty(String... values) {
        for (String value : values) {
            if (value != null && !value.isBlank()) return value;
        }
        return "";
    }

    private static double roundOneDecimal(double value) {
        return Math.round(value * 10.0) / 10.0;
    }

    public record OwnedLibrary(boolean libraryPublic, int totalCount, List<SteamDtos.OwnedGameItem> games) {}

    public record SearchHit(long appId, String name, String headerImage, SteamDtos.PriceSnapshot price) {}

    public record AppDetail(long appId, String name, String headerImage, boolean isFree,
                            SteamDtos.PriceSnapshot price, String releaseDate,
                            List<String> platforms, String shortDescription, Integer metacriticScore) {}

    public record FeaturedItem(long appId, String name, String headerImage,
                               SteamDtos.PriceSnapshot price, List<String> platforms,
                               String discountLabel) {}

    public record RawFeaturedCatalog(List<FeaturedItem> topSellers,
                                     List<FeaturedItem> specials,
                                     List<FeaturedItem> newReleases) {}
}
