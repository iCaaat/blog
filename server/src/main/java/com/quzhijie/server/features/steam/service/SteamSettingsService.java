package com.quzhijie.server.features.steam.service;

import com.quzhijie.server.features.steam.dto.SteamDtos;
import com.quzhijie.server.features.steam.mapper.SteamSettingsMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.net.URI;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
public class SteamSettingsService {
    private static final Pattern STEAM_ID64 = Pattern.compile("^7656\\d{13}$");
    private static final Pattern PROFILE_URL = Pattern.compile("steamcommunity\\.com/profiles/(7656\\d{13})", Pattern.CASE_INSENSITIVE);
    private static final Pattern VANITY_URL = Pattern.compile("steamcommunity\\.com/id/([^/?#]+)", Pattern.CASE_INSENSITIVE);
    private static final Pattern VANITY_NAME = Pattern.compile("^[A-Za-z0-9_-]{2,64}$");

    private final SteamSettingsMapper mapper;
    private final SteamKeyCipher cipher;
    private final SteamClient client;
    private final String envApiKey;
    private final String envSteamId;
    private final String envItadKey;
    private final String envDefaultRegion;
    private final String envProxyUrl;

    public SteamSettingsService(SteamSettingsMapper mapper,
                                SteamKeyCipher cipher,
                                SteamClient client,
                                @Value("${app.steam.web-api-key:}") String envApiKey,
                                @Value("${app.steam.steam-id:}") String envSteamId,
                                @Value("${app.steam.itad-api-key:}") String envItadKey,
                                @Value("${app.steam.default-region:CN}") String envDefaultRegion,
                                @Value("${app.steam.proxy-url:}") String envProxyUrl) {
        this.mapper = mapper;
        this.cipher = cipher;
        this.client = client;
        this.envApiKey = trimOrEmpty(envApiKey);
        this.envSteamId = trimOrEmpty(envSteamId);
        this.envItadKey = trimOrEmpty(envItadKey);
        this.envDefaultRegion = SteamDtos.normalizeRegion(envDefaultRegion, "CN");
        this.envProxyUrl = trimOrEmpty(envProxyUrl);
    }

    public SteamDtos.AdminSettingsView view() {
        return toView(current());
    }

    @Transactional
    public SteamDtos.AdminSettingsView save(SteamDtos.AdminSettingsDraft draft) {
        SteamDtos.StoredSettings previous = current();
        if (previous.revision() != draft.revision()) {
            throw conflict();
        }

        String region = SteamDtos.normalizeRegion(draft.defaultRegion(), "CN");
        String proxyUrl = validateProxyUrl(draft.proxyUrl());

        String encryptedApiKey = updateEncryptedKey(previous.encryptedApiKey(),
                draft.apiKey(), draft.clearApiKey(), "Steam Web API Key");
        String encryptedItadKey = updateEncryptedKey(previous.encryptedItadApiKey(),
                draft.itadApiKey(), draft.clearItadApiKey(), "ITAD API Key");

        String effectiveApiKey = decryptOrFallback(encryptedApiKey, envApiKey);
        String accountInput = trimOrEmpty(draft.accountInput());
        String resolvedSteamId = "";
        if (!accountInput.isEmpty()) {
            resolvedSteamId = parseOrResolveSteamId(accountInput, effectiveApiKey, proxyUrl);
        } else if (Boolean.TRUE.equals(draft.enabled())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "启用账号数据前请填写 SteamID 或个人主页链接");
        }

        if (Boolean.TRUE.equals(draft.enabled()) && !hasText(effectiveApiKey)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "启用账号数据前请配置 Steam Web API Key");
        }

        boolean steamIdChanged = !resolvedSteamId.equals(previous.steamId());
        String cacheJson = steamIdChanged ? null : previous.accountCacheJson();
        LocalDateTime cachedAt = steamIdChanged ? null : previous.accountCachedAt();

        int revision = previous.revision();
        SteamDtos.StoredSettings next = new SteamDtos.StoredSettings(
                Boolean.TRUE.equals(draft.enabled()),
                resolvedSteamId,
                accountInput,
                encryptedApiKey,
                encryptedItadKey,
                region,
                proxyUrl.isEmpty() ? null : proxyUrl,
                cacheJson,
                cachedAt,
                revision
        );

        if (revision == 0) {
            try {
                mapper.insert(new SteamDtos.StoredSettings(
                        next.enabled(), next.steamId(), next.vanityInput(),
                        next.encryptedApiKey(), next.encryptedItadApiKey(),
                        next.defaultRegion(), next.proxyUrl(),
                        next.accountCacheJson(), next.accountCachedAt(), 1));
            } catch (DuplicateKeyException duplicate) {
                throw conflict();
            }
        } else if (mapper.update(next) != 1) {
            throw conflict();
        }

        return toView(new SteamDtos.StoredSettings(
                next.enabled(), next.steamId(), next.vanityInput(),
                next.encryptedApiKey(), next.encryptedItadApiKey(),
                next.defaultRegion(), next.proxyUrl(),
                next.accountCacheJson(), next.accountCachedAt(), revision + 1));
    }

    public SteamDtos.ConnectivityTestResult testConnectivity() {
        RuntimeConfig config = runtimeConfig();

        boolean storeReachable = false;
        long storeStart = System.currentTimeMillis();
        String storeMessage;
        try {
            var prices = client.fetchBatchPriceOverviews(List.of(730L), config.defaultRegion(), config.proxyUrl());
            storeReachable = prices != null;
            storeMessage = "Steam 商店查价接口连通正常（区服 " + config.defaultRegion() + "）";
        } catch (RuntimeException failure) {
            storeMessage = extractMessage(failure, "Steam 商店查价接口连接失败");
        }
        long storeElapsed = Math.max(0, System.currentTimeMillis() - storeStart);

        boolean accountChecked = false;
        boolean accountReachable = false;
        long accountElapsed = 0;
        String resolvedSteamId = config.steamId();
        String personaName = null;
        String accountMessage;
        if (!hasText(config.apiKey()) || !hasText(config.steamId())) {
            accountMessage = "尚未同时配置 SteamID 和 Steam Web API Key，已跳过账号接口测试";
        } else {
            accountChecked = true;
            long accountStart = System.currentTimeMillis();
            try {
                SteamDtos.PlayerProfile profile = client.fetchPlayerSummary(
                        config.steamId(), config.apiKey(), config.proxyUrl());
                accountReachable = true;
                resolvedSteamId = profile.steamId();
                personaName = profile.personaName();
                accountMessage = "账号资料读取成功：" + personaName;
            } catch (RuntimeException failure) {
                accountMessage = extractMessage(failure, "Steam 账号接口连接失败");
            }
            accountElapsed = Math.max(0, System.currentTimeMillis() - accountStart);
        }

        boolean itadChecked = false;
        boolean itadReachable = false;
        String itadMessage;
        if (!hasText(config.itadApiKey())) {
            itadMessage = "未配置 ITAD API Key（可选，留空不影响基础查价）";
        } else {
            itadChecked = true;
            try {
                itadReachable = client.probeItad(config.itadApiKey(), config.proxyUrl());
                itadMessage = itadReachable ? "ITAD 史低接口连通正常" : "ITAD 返回结构异常";
            } catch (RuntimeException failure) {
                itadMessage = extractMessage(failure, "ITAD 接口连接失败");
            }
        }

        return new SteamDtos.ConnectivityTestResult(
                storeReachable, storeElapsed, storeMessage,
                accountChecked, accountReachable, accountElapsed,
                resolvedSteamId, personaName, accountMessage,
                itadChecked, itadReachable, itadMessage
        );
    }

    public SteamDtos.StoredSettings current() {
        SteamDtos.StoredSettings stored = mapper.find();
        if (stored != null) return stored;
        return new SteamDtos.StoredSettings(
                hasText(envSteamId) && hasText(envApiKey),
                envSteamId,
                envSteamId,
                null,
                null,
                envDefaultRegion,
                envProxyUrl.isEmpty() ? null : envProxyUrl,
                null,
                null,
                0
        );
    }

    public RuntimeConfig runtimeConfig() {
        SteamDtos.StoredSettings stored = current();
        String apiKey = decryptOrFallbackSafe(stored.encryptedApiKey(), envApiKey);
        String itadKey = decryptOrFallbackSafe(stored.encryptedItadApiKey(), envItadKey);
        String steamId = hasText(stored.steamId()) ? stored.steamId() : envSteamId;
        String proxyUrl = hasText(stored.proxyUrl()) ? stored.proxyUrl() : null;
        return new RuntimeConfig(
                stored.enabled(),
                steamId,
                apiKey,
                itadKey,
                SteamDtos.normalizeRegion(stored.defaultRegion(), envDefaultRegion),
                proxyUrl,
                stored.accountCacheJson(),
                stored.accountCachedAt()
        );
    }

    public void saveAccountCache(String cacheJson, LocalDateTime cachedAt) {
        mapper.updateAccountCache(cacheJson, cachedAt);
    }

    private String parseOrResolveSteamId(String input, String apiKey, String proxyUrl) {
        if (STEAM_ID64.matcher(input).matches()) return input;
        Matcher profileMatcher = PROFILE_URL.matcher(input);
        if (profileMatcher.find()) return profileMatcher.group(1);

        String vanity = null;
        Matcher vanityMatcher = VANITY_URL.matcher(input);
        if (vanityMatcher.find()) {
            vanity = vanityMatcher.group(1);
        } else if (VANITY_NAME.matcher(input).matches()) {
            vanity = input;
        }
        if (vanity == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "无法识别该 Steam 账号格式，请填写 17 位 SteamID、自定义 ID 或 steamcommunity.com 个人主页链接");
        }
        if (!hasText(apiKey)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "解析自定义短链 ID 需要先填写 Steam Web API Key，或直接填写 17 位 SteamID64");
        }
        return client.resolveVanityUrl(vanity, apiKey, proxyUrl);
    }

    private String updateEncryptedKey(String previousEncrypted, String newPlain, Boolean clearFlag, String label) {
        if (Boolean.TRUE.equals(clearFlag)) {
            if (hasText(newPlain)) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, label + " 请选择保留、更新或清除其中一种操作");
            }
            return null;
        }
        if (hasText(newPlain)) {
            return cipher.encrypt(newPlain.trim());
        }
        return previousEncrypted;
    }

    private String decryptOrFallback(String encrypted, String envValue) {
        if (encrypted != null && !encrypted.isBlank()) {
            return cipher.decrypt(encrypted);
        }
        return envValue;
    }

    private String decryptOrFallbackSafe(String encrypted, String envValue) {
        if (encrypted != null && !encrypted.isBlank()) {
            try {
                return cipher.decrypt(encrypted);
            } catch (RuntimeException ignored) {
                return envValue;
            }
        }
        return envValue;
    }

    private String validateProxyUrl(String value) {
        String trimmed = trimOrEmpty(value);
        if (trimmed.isEmpty()) return "";
        try {
            URI uri = URI.create(trimmed);
            String scheme = uri.getScheme();
            boolean validScheme = "http".equalsIgnoreCase(scheme) || "https".equalsIgnoreCase(scheme);
            boolean validHost = uri.getHost() != null && !uri.getHost().isBlank();
            boolean noUserInfo = uri.getUserInfo() == null;
            boolean noQuery = uri.getQuery() == null && uri.getFragment() == null;
            boolean validPath = uri.getPath() == null || uri.getPath().isEmpty() || "/".equals(uri.getPath());
            int port = uri.getPort();
            boolean validPort = port == -1 || (port >= 1 && port <= 65535);
            if (validScheme && validHost && noUserInfo && noQuery && validPath && validPort) {
                return trimmed.replaceAll("/+$", "");
            }
        } catch (IllegalArgumentException ignored) {
        }
        throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                "请输入有效的 HTTP/HTTPS 代理地址，例如 http://127.0.0.1:7890");
    }

    private SteamDtos.AdminSettingsView toView(SteamDtos.StoredSettings settings) {
        SteamDtos.KeySource apiSource = settings.encryptedApiKey() != null ? SteamDtos.KeySource.DATABASE
                : hasText(envApiKey) ? SteamDtos.KeySource.ENVIRONMENT : SteamDtos.KeySource.NONE;
        SteamDtos.KeySource itadSource = settings.encryptedItadApiKey() != null ? SteamDtos.KeySource.DATABASE
                : hasText(envItadKey) ? SteamDtos.KeySource.ENVIRONMENT : SteamDtos.KeySource.NONE;
        Instant cachedAt = settings.accountCachedAt() == null ? null
                : settings.accountCachedAt().toInstant(ZoneOffset.UTC);
        return new SteamDtos.AdminSettingsView(
                settings.enabled(),
                settings.steamId(),
                settings.vanityInput(),
                SteamDtos.normalizeRegion(settings.defaultRegion(), envDefaultRegion),
                settings.proxyUrl() == null ? "" : settings.proxyUrl(),
                apiSource,
                itadSource,
                cipher.ready(),
                cachedAt,
                settings.revision()
        );
    }

    private static String extractMessage(RuntimeException failure, String fallback) {
        if (failure instanceof ResponseStatusException rse && rse.getReason() != null && !rse.getReason().isBlank()) {
            return rse.getReason();
        }
        return fallback;
    }

    private static boolean hasText(String value) {
        return value != null && !value.isBlank();
    }

    private static String trimOrEmpty(String value) {
        return value == null ? "" : value.trim();
    }

    private static ResponseStatusException conflict() {
        return new ResponseStatusException(HttpStatus.CONFLICT, "Steam 配置已被修改，请刷新后重试");
    }

    public record RuntimeConfig(boolean enabled, String steamId, String apiKey, String itadApiKey,
                                String defaultRegion, String proxyUrl,
                                String accountCacheJson, LocalDateTime accountCachedAt) {}
}
