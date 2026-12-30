package com.quzhijie.server.features.steam.service;

import com.quzhijie.server.features.steam.dto.SteamDtos;
import com.quzhijie.server.features.steam.mapper.SteamWatchlistMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.ObjectMapper;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

@Service
public class SteamService {
    private static final Pattern APP_ID_ONLY = Pattern.compile("^(\\d{1,12})$");
    private static final Pattern STORE_APP_URL = Pattern.compile("store\\.steampowered\\.com/app/(\\d{1,12})", Pattern.CASE_INSENSITIVE);
    private static final Pattern STEAM_URI = Pattern.compile("steam://store/(\\d{1,12})", Pattern.CASE_INSENSITIVE);
    private static final Duration FEATURED_CACHE_TTL = Duration.ofMinutes(15);

    private final SteamSettingsService settingsService;
    private final SteamWatchlistMapper watchlistMapper;
    private final SteamClient client;
    private final ObjectMapper objectMapper;
    private final Duration accountCacheTtl;
    private final Map<String, CachedFeatured> featuredCache = new ConcurrentHashMap<>();

    public SteamService(SteamSettingsService settingsService,
                        SteamWatchlistMapper watchlistMapper,
                        SteamClient client,
                        ObjectMapper objectMapper,
                        @Value("${app.steam.account-cache-minutes:15}") int cacheMinutes) {
        this.settingsService = settingsService;
        this.watchlistMapper = watchlistMapper;
        this.client = client;
        this.objectMapper = objectMapper;
        this.accountCacheTtl = Duration.ofMinutes(Math.max(1, cacheMinutes));
    }

    public SteamDtos.AccountOverview getAccountOverview(boolean forceRefresh) {
        var config = settingsService.runtimeConfig();
        if (!config.enabled() || !hasText(config.steamId()) || !hasText(config.apiKey())) {
            return new SteamDtos.AccountOverview(false, false, null, null, null, null, List.of(), List.of());
        }

        SteamDtos.AccountCache cached = readCache(config.accountCacheJson());
        Instant cachedAt = config.accountCachedAt() == null ? null : config.accountCachedAt().toInstant(ZoneOffset.UTC);
        boolean cacheFresh = cached != null && cachedAt != null
                && Duration.between(cachedAt, Instant.now()).compareTo(accountCacheTtl) < 0;

        if (!forceRefresh && cacheFresh) {
            return new SteamDtos.AccountOverview(true, false, null, cachedAt,
                    cached.profile(), cached.stats(), cached.recentGames(), cached.topGames());
        }

        try {
            SteamDtos.PlayerProfile profile = client.fetchPlayerSummary(
                    config.steamId(), config.apiKey(), config.proxyUrl());
            SteamClient.OwnedLibrary owned = client.fetchOwnedGames(
                    config.steamId(), config.apiKey(), config.proxyUrl());
            List<SteamDtos.OwnedGameItem> recent = owned.libraryPublic()
                    ? client.fetchRecentlyPlayed(config.steamId(), config.apiKey(), config.proxyUrl())
                    : List.of();
            if (recent.isEmpty() && owned.libraryPublic()) {
                recent = SteamClient.fallbackRecentGames(owned.games());
            }
            List<SteamDtos.OwnedGameItem> top = owned.libraryPublic()
                    ? SteamClient.topPlayedGames(owned.games())
                    : List.of();
            SteamDtos.AccountStats stats = SteamClient.computeStats(
                    owned.libraryPublic(), owned.totalCount(), owned.games(), recent);
            Map<Long, Integer> ownedPlaytime = owned.games().stream()
                    .collect(Collectors.toMap(
                            SteamDtos.OwnedGameItem::appId,
                            SteamDtos.OwnedGameItem::playtimeForeverMinutes,
                            Math::max,
                            LinkedHashMap::new));

            SteamDtos.AccountCache fresh = new SteamDtos.AccountCache(profile, stats, recent, top, ownedPlaytime);
            Instant now = Instant.now().truncatedTo(ChronoUnit.MILLIS);
            String json = objectMapper.writeValueAsString(fresh);
            settingsService.saveAccountCache(json, LocalDateTime.ofInstant(now, ZoneOffset.UTC));

            String warning = owned.libraryPublic()
                    ? null
                    : "该 Steam 账号的「游戏详情」隐私权限未设为公开，仅展示基础资料。";
            return new SteamDtos.AccountOverview(true, false, warning, now,
                    fresh.profile(), fresh.stats(), fresh.recentGames(), fresh.topGames());
        } catch (RuntimeException failure) {
            String message = failure instanceof ResponseStatusException rse && rse.getReason() != null
                    ? rse.getReason() : "刷新 Steam 账号数据失败";
            if (cached != null) {
                return new SteamDtos.AccountOverview(true, true, message + "，当前展示上次缓存数据。", cachedAt,
                        cached.profile(), cached.stats(), cached.recentGames(), cached.topGames());
            }
            return new SteamDtos.AccountOverview(true, true, message, null, null, null, List.of(), List.of());
        }
    }

    public SteamDtos.GameSearchResult searchGames(String rawQuery, String requestedRegion) {
        var config = settingsService.runtimeConfig();
        String region = SteamDtos.normalizeRegion(requestedRegion, config.defaultRegion());
        String query = rawQuery == null ? "" : rawQuery.trim();
        if (query.isEmpty()) {
            return new SteamDtos.GameSearchResult("", region, List.of());
        }

        Map<Long, Integer> ownedMap = ownedPlaytimeMap(config);
        Map<Long, SteamDtos.WatchlistRow> watchMap = watchlistByAppId();

        Long directAppId = extractAppId(query);
        if (directAppId != null) {
            SteamDtos.GamePriceCard card = fetchPriceCard(directAppId, region, config, ownedMap, watchMap);
            return new SteamDtos.GameSearchResult(query, region, card == null ? List.of() : List.of(card));
        }

        List<SteamClient.SearchHit> hits = client.searchStore(query, region, config.proxyUrl());
        if (hits.isEmpty()) {
            return new SteamDtos.GameSearchResult(query, region, List.of());
        }
        List<Long> appIds = hits.stream().map(SteamClient.SearchHit::appId).toList();
        Map<Long, SteamDtos.HistoryLowSnapshot> historyLows = client.fetchItadHistoricalLows(
                appIds, region, config.itadApiKey(), config.proxyUrl());

        List<SteamDtos.GamePriceCard> cards = new ArrayList<>();
        for (SteamClient.SearchHit hit : hits) {
            SteamDtos.PriceSnapshot price = hit.price();
            SteamDtos.HistoryLowSnapshot low = historyLows.get(hit.appId());
            Integer ownedMin = ownedMap.get(hit.appId());
            SteamDtos.WatchlistRow watched = watchMap.get(hit.appId());
            String currency = price != null ? price.currency() : SteamDtos.currencyForRegion(region);
            boolean isFree = price != null && price.isFree();
            Integer initial = price != null ? price.initialCents() : null;
            Integer finalCents = price != null ? price.finalCents() : null;
            int discount = price != null ? price.discountPercent() : 0;
            String initialFmt = price != null ? price.initialFormatted() : "";
            String finalFmt = price != null ? price.finalFormatted() : "";
            Integer lowCents = low != null ? low.cents() : null;
            String lowFmt = low != null ? SteamDtos.formatCents(low.cents(), low.currency()) : "";

            cards.add(new SteamDtos.GamePriceCard(
                    hit.appId(),
                    hit.name(),
                    hit.headerImage(),
                    SteamClient.storeUrl(hit.appId()),
                    region,
                    currency,
                    isFree,
                    initial,
                    finalCents,
                    discount,
                    initialFmt,
                    finalFmt,
                    lowCents,
                    lowFmt,
                    "",
                    List.of(),
                    "",
                    null,
                    ownedMin != null,
                    ownedMin,
                    watched != null,
                    watched != null ? watched.lowestCents() : null,
                    watched != null ? watched.targetCents() : null
            ));
        }
        return new SteamDtos.GameSearchResult(query, region, cards);
    }

    public SteamDtos.FeaturedCatalog getFeaturedGames(String requestedRegion, boolean forceRefresh) {
        var config = settingsService.runtimeConfig();
        String region = SteamDtos.normalizeRegion(requestedRegion, config.defaultRegion());
        CachedFeatured cached = featuredCache.get(region);
        Instant now = Instant.now().truncatedTo(ChronoUnit.MILLIS);
        boolean fresh = cached != null && Duration.between(cached.fetchedAt(), now).compareTo(FEATURED_CACHE_TTL) < 0;

        CachedFeatured active = cached;
        if (forceRefresh || !fresh) {
            try {
                SteamClient.RawFeaturedCatalog raw = client.fetchFeaturedCategories(region, config.proxyUrl());
                active = new CachedFeatured(now, raw);
                featuredCache.put(region, active);
            } catch (RuntimeException failure) {
                if (cached == null) throw failure;
            }
        }

        Map<Long, Integer> ownedMap = ownedPlaytimeMap(config);
        Map<Long, SteamDtos.WatchlistRow> watchMap = watchlistByAppId();
        return new SteamDtos.FeaturedCatalog(
                region,
                active.fetchedAt(),
                mapFeaturedItems(active.raw().topSellers(), region, ownedMap, watchMap),
                mapFeaturedItems(active.raw().specials(), region, ownedMap, watchMap),
                mapFeaturedItems(active.raw().newReleases(), region, ownedMap, watchMap)
        );
    }

    private List<SteamDtos.GamePriceCard> mapFeaturedItems(List<SteamClient.FeaturedItem> items,
                                                           String region,
                                                           Map<Long, Integer> ownedMap,
                                                           Map<Long, SteamDtos.WatchlistRow> watchMap) {
        if (items == null || items.isEmpty()) return List.of();
        List<SteamDtos.GamePriceCard> cards = new ArrayList<>(items.size());
        for (SteamClient.FeaturedItem item : items) {
            SteamDtos.PriceSnapshot price = item.price();
            Integer ownedMin = ownedMap.get(item.appId());
            SteamDtos.WatchlistRow watched = watchMap.get(item.appId());
            cards.add(new SteamDtos.GamePriceCard(
                    item.appId(),
                    item.name(),
                    item.headerImage(),
                    SteamClient.storeUrl(item.appId()),
                    region,
                    price != null ? price.currency() : SteamDtos.currencyForRegion(region),
                    price != null && price.isFree(),
                    price != null ? price.initialCents() : null,
                    price != null ? price.finalCents() : null,
                    price != null ? price.discountPercent() : 0,
                    price != null ? price.initialFormatted() : "",
                    price != null ? price.finalFormatted() : "",
                    null,
                    "",
                    item.discountLabel(),
                    item.platforms(),
                    "",
                    null,
                    ownedMin != null,
                    ownedMin,
                    watched != null,
                    watched != null ? watched.lowestCents() : null,
                    watched != null ? watched.targetCents() : null
            ));
        }
        return cards;
    }

    private record CachedFeatured(Instant fetchedAt, SteamClient.RawFeaturedCatalog raw) {}

    public SteamDtos.GamePriceCard getAppDetail(long appId, String requestedRegion) {
        if (appId <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "无效的 Steam AppID");
        }
        var config = settingsService.runtimeConfig();
        String region = SteamDtos.normalizeRegion(requestedRegion, config.defaultRegion());
        SteamDtos.GamePriceCard card = fetchPriceCard(appId, region, config,
                ownedPlaytimeMap(config), watchlistByAppId());
        if (card == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "未找到该 Steam 游戏信息");
        }
        return card;
    }

    public List<SteamDtos.WatchlistItemView> listWatchlist() {
        var config = settingsService.runtimeConfig();
        Map<Long, Integer> ownedMap = ownedPlaytimeMap(config);
        return watchlistMapper.findAll().stream()
                .map(row -> toWatchlistView(row, ownedMap))
                .toList();
    }

    @Transactional
    public SteamDtos.WatchlistItemView addWatchlist(SteamDtos.AddWatchlistRequest request) {
        var config = settingsService.runtimeConfig();
        String region = SteamDtos.normalizeRegion(request.region(), config.defaultRegion());
        long appId = request.appId();
        String note = request.note() == null ? "" : request.note().trim();

        SteamClient.AppDetail detail = client.fetchAppDetail(appId, region, config.proxyUrl());
        if (detail == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "未在 Steam 商店找到 AppID " + appId);
        }
        Map<Long, SteamDtos.HistoryLowSnapshot> lows = client.fetchItadHistoricalLows(
                List.of(appId), region, config.itadApiKey(), config.proxyUrl());
        SteamDtos.HistoryLowSnapshot low = lows.get(appId);

        LocalDateTime now = utcNow();
        SteamDtos.PriceSnapshot price = detail.price();
        String currency = price != null ? price.currency() : SteamDtos.currencyForRegion(region);
        Integer initialCents = price != null ? price.initialCents() : null;
        Integer finalCents = price != null ? price.finalCents() : null;
        int discount = price != null ? price.discountPercent() : 0;
        String finalFmt = price != null ? price.finalFormatted() : "";

        SteamDtos.WatchlistRow existing = watchlistMapper.findByAppId(appId);
        Integer lowestCents = computeLowest(existing, region, currency, finalCents);
        Integer historyLowCents = low != null ? low.cents()
                : (existing != null && region.equals(existing.region()) ? existing.historyLowCents() : null);
        String historyLowCurrency = low != null ? low.currency()
                : (existing != null && region.equals(existing.region()) ? existing.historyLowCurrency() : null);
        Integer targetCents = request.targetCents() != null
                ? request.targetCents() : (existing != null ? existing.targetCents() : null);
        String finalNote = !note.isEmpty() ? note : (existing != null ? existing.note() : "");

        SteamDtos.WatchlistRow row = new SteamDtos.WatchlistRow(
                appId,
                detail.name(),
                detail.headerImage(),
                region,
                currency,
                detail.isFree(),
                initialCents,
                finalCents,
                discount,
                finalFmt,
                lowestCents,
                historyLowCents,
                historyLowCurrency,
                targetCents,
                finalNote,
                detail.releaseDate(),
                now,
                existing != null ? existing.createdAt() : now
        );
        if (existing == null) {
            watchlistMapper.insert(row);
        } else {
            watchlistMapper.update(row);
        }
        return toWatchlistView(row, ownedPlaytimeMap(config));
    }

    @Transactional
    public SteamDtos.WatchlistItemView updateWatchlist(long appId, SteamDtos.UpdateWatchlistRequest request) {
        SteamDtos.WatchlistRow existing = watchlistMapper.findByAppId(appId);
        if (existing == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "关注列表中不存在该游戏");
        }
        var config = settingsService.runtimeConfig();
        String nextRegion = hasText(request.region())
                ? SteamDtos.normalizeRegion(request.region(), existing.region())
                : existing.region();
        Integer nextTarget = Boolean.TRUE.equals(request.clearTarget())
                ? null
                : (request.targetCents() != null ? request.targetCents() : existing.targetCents());
        String nextNote = request.note() != null ? request.note().trim() : existing.note();

        boolean regionChanged = !nextRegion.equalsIgnoreCase(existing.region());
        SteamDtos.WatchlistRow next = existing;
        if (regionChanged) {
            SteamClient.AppDetail detail = client.fetchAppDetail(appId, nextRegion, config.proxyUrl());
            if (detail != null) {
                SteamDtos.PriceSnapshot price = detail.price();
                String currency = price != null ? price.currency() : SteamDtos.currencyForRegion(nextRegion);
                Integer finalCents = price != null ? price.finalCents() : null;
                Map<Long, SteamDtos.HistoryLowSnapshot> lows = client.fetchItadHistoricalLows(
                        List.of(appId), nextRegion, config.itadApiKey(), config.proxyUrl());
                SteamDtos.HistoryLowSnapshot low = lows.get(appId);
                next = new SteamDtos.WatchlistRow(
                        existing.appId(),
                        detail.name(),
                        detail.headerImage(),
                        nextRegion,
                        currency,
                        detail.isFree(),
                        price != null ? price.initialCents() : null,
                        finalCents,
                        price != null ? price.discountPercent() : 0,
                        price != null ? price.finalFormatted() : "",
                        finalCents,
                        low != null ? low.cents() : null,
                        low != null ? low.currency() : null,
                        nextTarget,
                        nextNote,
                        detail.releaseDate(),
                        utcNow(),
                        existing.createdAt()
                );
            } else {
                next = copyWithTargetAndNote(existing, nextRegion, nextTarget, nextNote);
            }
        } else {
            next = copyWithTargetAndNote(existing, nextRegion, nextTarget, nextNote);
        }
        watchlistMapper.update(next);
        return toWatchlistView(next, ownedPlaytimeMap(config));
    }

    @Transactional
    public void removeWatchlist(long appId) {
        if (watchlistMapper.deleteByAppId(appId) == 0) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "关注列表中不存在该游戏");
        }
    }

    @Transactional
    public SteamDtos.WatchlistRefreshResult refreshWatchlist() {
        var config = settingsService.runtimeConfig();
        List<SteamDtos.WatchlistRow> rows = watchlistMapper.findAll();
        if (rows.isEmpty()) {
            return new SteamDtos.WatchlistRefreshResult(0, 0, 0, Instant.now().truncatedTo(ChronoUnit.MILLIS), List.of());
        }

        Map<String, List<SteamDtos.WatchlistRow>> byRegion = rows.stream()
                .collect(Collectors.groupingBy(r -> SteamDtos.normalizeRegion(r.region(), config.defaultRegion()),
                        LinkedHashMap::new, Collectors.toList()));

        int updated = 0;
        int failed = 0;
        LocalDateTime now = utcNow();

        for (var entry : byRegion.entrySet()) {
            String region = entry.getKey();
            List<Long> appIds = entry.getValue().stream().map(SteamDtos.WatchlistRow::appId).toList();
            Map<Long, SteamDtos.PriceSnapshot> prices;
            try {
                prices = client.fetchBatchPriceOverviews(appIds, region, config.proxyUrl());
            } catch (RuntimeException ignored) {
                failed += entry.getValue().size();
                continue;
            }
            Map<Long, SteamDtos.HistoryLowSnapshot> lows = client.fetchItadHistoricalLows(
                    appIds, region, config.itadApiKey(), config.proxyUrl());

            for (SteamDtos.WatchlistRow row : entry.getValue()) {
                SteamDtos.PriceSnapshot price = prices.get(row.appId());
                if (price == null) {
                    failed++;
                    continue;
                }
                boolean isFree = row.isFree() || price.isFree();
                String currency = hasText(price.currency()) ? price.currency() : row.currency();
                Integer initialCents = isFree ? 0 : (price.found() ? price.initialCents() : row.initialCents());
                Integer finalCents = isFree ? 0 : (price.found() ? price.finalCents() : row.finalCents());
                int discount = isFree ? 0 : (price.found() ? price.discountPercent() : 0);
                String formatted = isFree ? "免费开玩"
                        : (price.found() ? price.finalFormatted() : row.priceFormatted());
                Integer lowestCents = isFree ? 0 : computeLowest(row, region, currency, finalCents);

                SteamDtos.HistoryLowSnapshot low = lows.get(row.appId());
                Integer historyLowCents = low != null ? low.cents() : row.historyLowCents();
                String historyLowCurrency = low != null ? low.currency() : row.historyLowCurrency();

                SteamDtos.WatchlistRow next = new SteamDtos.WatchlistRow(
                        row.appId(), row.name(), row.headerImage(), region, currency, isFree,
                        initialCents, finalCents, discount, formatted, lowestCents,
                        historyLowCents, historyLowCurrency, row.targetCents(), row.note(),
                        row.releaseDate(), now, row.createdAt()
                );
                watchlistMapper.update(next);
                updated++;
            }
        }

        Map<Long, Integer> ownedMap = ownedPlaytimeMap(config);
        List<SteamDtos.WatchlistItemView> views = watchlistMapper.findAll().stream()
                .map(row -> toWatchlistView(row, ownedMap))
                .toList();
        return new SteamDtos.WatchlistRefreshResult(
                rows.size(), updated, failed, now.toInstant(ZoneOffset.UTC), views);
    }

    private SteamDtos.GamePriceCard fetchPriceCard(long appId,
                                                   String region,
                                                   SteamSettingsService.RuntimeConfig config,
                                                   Map<Long, Integer> ownedMap,
                                                   Map<Long, SteamDtos.WatchlistRow> watchMap) {
        SteamClient.AppDetail detail = client.fetchAppDetail(appId, region, config.proxyUrl());
        if (detail == null) return null;
        Map<Long, SteamDtos.HistoryLowSnapshot> lows = client.fetchItadHistoricalLows(
                List.of(appId), region, config.itadApiKey(), config.proxyUrl());
        SteamDtos.HistoryLowSnapshot low = lows.get(appId);
        SteamDtos.PriceSnapshot price = detail.price();
        Integer ownedMin = ownedMap.get(appId);
        SteamDtos.WatchlistRow watched = watchMap.get(appId);
        return new SteamDtos.GamePriceCard(
                detail.appId(),
                detail.name(),
                detail.headerImage(),
                SteamClient.storeUrl(detail.appId()),
                region,
                price != null ? price.currency() : SteamDtos.currencyForRegion(region),
                detail.isFree(),
                price != null ? price.initialCents() : null,
                price != null ? price.finalCents() : null,
                price != null ? price.discountPercent() : 0,
                price != null ? price.initialFormatted() : "",
                price != null ? price.finalFormatted() : "",
                low != null ? low.cents() : null,
                low != null ? SteamDtos.formatCents(low.cents(), low.currency()) : "",
                detail.releaseDate(),
                detail.platforms(),
                detail.shortDescription(),
                detail.metacriticScore(),
                ownedMin != null,
                ownedMin,
                watched != null,
                watched != null ? watched.lowestCents() : null,
                watched != null ? watched.targetCents() : null
        );
    }

    private SteamDtos.WatchlistItemView toWatchlistView(SteamDtos.WatchlistRow row,
                                                        Map<Long, Integer> ownedMap) {
        Integer ownedMin = ownedMap.get(row.appId());
        String initialFmt = row.isFree() ? "免费" : SteamDtos.formatCents(row.initialCents(), row.currency());
        String finalFmt = row.isFree() ? "免费开玩"
                : (hasText(row.priceFormatted()) ? row.priceFormatted()
                : SteamDtos.formatCents(row.finalCents(), row.currency()));
        String lowestFmt = row.lowestCents() == null ? ""
                : (row.isFree() ? "免费" : SteamDtos.formatCents(row.lowestCents(), row.currency()));
        String historyCurrency = hasText(row.historyLowCurrency()) ? row.historyLowCurrency() : row.currency();
        String historyFmt = row.historyLowCents() == null ? ""
                : SteamDtos.formatCents(row.historyLowCents(), historyCurrency);
        String targetFmt = row.targetCents() == null ? ""
                : SteamDtos.formatCents(row.targetCents(), row.currency());

        boolean targetReached = row.finalCents() != null && row.targetCents() != null
                && row.finalCents() <= row.targetCents();
        boolean atHistoryLow = row.finalCents() != null && row.finalCents() > 0 && (
                (row.historyLowCents() != null && Objects.equals(historyCurrency, row.currency())
                        && row.finalCents() <= row.historyLowCents())
                        || (row.historyLowCents() == null && row.lowestCents() != null
                        && row.discountPercent() > 0 && row.finalCents() <= row.lowestCents())
        );

        return new SteamDtos.WatchlistItemView(
                row.appId(),
                row.name(),
                row.headerImage(),
                SteamClient.storeUrl(row.appId()),
                row.region(),
                row.currency(),
                row.isFree(),
                row.initialCents(),
                row.finalCents(),
                row.discountPercent(),
                initialFmt,
                finalFmt,
                row.lowestCents(),
                lowestFmt,
                row.historyLowCents(),
                historyFmt,
                row.targetCents(),
                targetFmt,
                targetReached,
                atHistoryLow,
                row.note(),
                row.releaseDate(),
                ownedMin != null,
                ownedMin,
                row.priceUpdatedAt() == null ? null : row.priceUpdatedAt().toInstant(ZoneOffset.UTC),
                row.createdAt() == null ? null : row.createdAt().toInstant(ZoneOffset.UTC)
        );
    }

    private Integer computeLowest(SteamDtos.WatchlistRow existing, String region, String currency, Integer finalCents) {
        if (finalCents == null) {
            return existing != null && region.equalsIgnoreCase(existing.region()) ? existing.lowestCents() : null;
        }
        if (existing == null || !region.equalsIgnoreCase(existing.region())
                || !currency.equalsIgnoreCase(existing.currency()) || existing.lowestCents() == null) {
            return finalCents;
        }
        return Math.min(existing.lowestCents(), finalCents);
    }

    private SteamDtos.WatchlistRow copyWithTargetAndNote(SteamDtos.WatchlistRow row,
                                                         String region,
                                                         Integer targetCents,
                                                         String note) {
        return new SteamDtos.WatchlistRow(
                row.appId(), row.name(), row.headerImage(), region, row.currency(), row.isFree(),
                row.initialCents(), row.finalCents(), row.discountPercent(), row.priceFormatted(),
                row.lowestCents(), row.historyLowCents(), row.historyLowCurrency(),
                targetCents, note, row.releaseDate(), row.priceUpdatedAt(), row.createdAt()
        );
    }

    private Map<Long, Integer> ownedPlaytimeMap(SteamSettingsService.RuntimeConfig config) {
        SteamDtos.AccountCache cache = readCache(config.accountCacheJson());
        if (cache == null || cache.ownedPlaytimeByAppId() == null) return Map.of();
        return cache.ownedPlaytimeByAppId();
    }

    private Map<Long, SteamDtos.WatchlistRow> watchlistByAppId() {
        return watchlistMapper.findAll().stream()
                .collect(Collectors.toMap(SteamDtos.WatchlistRow::appId, Function.identity(), (a, b) -> a));
    }

    private SteamDtos.AccountCache readCache(String json) {
        if (json == null || json.isBlank()) return null;
        try {
            return objectMapper.readValue(json, SteamDtos.AccountCache.class);
        } catch (RuntimeException ignored) {
            return null;
        }
    }

    public static Long extractAppId(String input) {
        String trimmed = input == null ? "" : input.trim();
        Matcher only = APP_ID_ONLY.matcher(trimmed);
        if (only.matches()) return safePositiveLong(only.group(1));
        Matcher url = STORE_APP_URL.matcher(trimmed);
        if (url.find()) return safePositiveLong(url.group(1));
        Matcher uri = STEAM_URI.matcher(trimmed);
        if (uri.find()) return safePositiveLong(uri.group(1));
        return null;
    }

    private static Long safePositiveLong(String digits) {
        try {
            long value = Long.parseLong(digits);
            return value > 0 ? value : null;
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

    private static LocalDateTime utcNow() {
        return LocalDateTime.ofInstant(Instant.now().truncatedTo(ChronoUnit.MILLIS), ZoneOffset.UTC);
    }

    private static boolean hasText(String value) {
        return value != null && !value.isBlank();
    }
}
