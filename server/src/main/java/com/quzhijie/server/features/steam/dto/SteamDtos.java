package com.quzhijie.server.features.steam.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

public final class SteamDtos {
    public static final Set<String> SUPPORTED_REGIONS = Set.of("CN", "HK", "US", "JP", "GB", "DE");

    private SteamDtos() {}

    public static String normalizeRegion(String region, String fallback) {
        if (region != null) {
            String upper = region.trim().toUpperCase(Locale.ROOT);
            if (SUPPORTED_REGIONS.contains(upper)) return upper;
        }
        if (fallback != null) {
            String upperFallback = fallback.trim().toUpperCase(Locale.ROOT);
            if (SUPPORTED_REGIONS.contains(upperFallback)) return upperFallback;
        }
        return "CN";
    }

    public static String currencyForRegion(String region) {
        return switch (normalizeRegion(region, "CN")) {
            case "HK" -> "HKD";
            case "US" -> "USD";
            case "JP" -> "JPY";
            case "GB" -> "GBP";
            case "DE" -> "EUR";
            default -> "CNY";
        };
    }

    public static String formatCents(Integer cents, String currency) {
        if (cents == null) return "";
        String symbol = switch (currency == null ? "CNY" : currency.toUpperCase(Locale.ROOT)) {
            case "CNY" -> "¥";
            case "HKD" -> "HK$";
            case "USD" -> "$";
            case "JPY" -> "¥";
            case "GBP" -> "£";
            case "EUR" -> "€";
            default -> currency + " ";
        };
        if ("JPY".equalsIgnoreCase(currency)) {
            return symbol + (cents / 100);
        }
        return symbol + String.format(Locale.ROOT, "%.2f", cents / 100.0);
    }

    public enum KeySource { DATABASE, ENVIRONMENT, NONE }

    public record StoredSettings(boolean enabled, String steamId, String vanityInput,
                                 String encryptedApiKey, String encryptedItadApiKey,
                                 String defaultRegion, String proxyUrl,
                                 String accountCacheJson, LocalDateTime accountCachedAt,
                                 int revision) {}

    public record AdminSettingsView(boolean enabled, String steamId, String vanityInput,
                                    String defaultRegion, String proxyUrl,
                                    KeySource apiKeySource, KeySource itadKeySource,
                                    boolean encryptionReady, Instant accountCachedAt,
                                    int revision) {}

    public record AdminSettingsDraft(@NotNull Boolean enabled,
                                     @Size(max = 255) String accountInput,
                                     @Size(max = 8) String defaultRegion,
                                     @Size(max = 500) String proxyUrl,
                                     @Size(max = 512) String apiKey,
                                     Boolean clearApiKey,
                                     @Size(max = 512) String itadApiKey,
                                     Boolean clearItadApiKey,
                                     @NotNull @PositiveOrZero Integer revision) {}

    public record ConnectivityTestResult(boolean storeReachable, long storeElapsedMs, String storeMessage,
                                         boolean accountChecked, boolean accountReachable, long accountElapsedMs,
                                         String resolvedSteamId, String personaName, String accountMessage,
                                         boolean itadChecked, boolean itadReachable, String itadMessage) {}

    public record AccountCache(PlayerProfile profile, AccountStats stats,
                               List<OwnedGameItem> recentGames, List<OwnedGameItem> topGames,
                               Map<Long, Integer> ownedPlaytimeByAppId) {}

    public record AccountOverview(boolean configured, boolean stale, String warning, Instant fetchedAt,
                                  PlayerProfile profile, AccountStats stats,
                                  List<OwnedGameItem> recentGames, List<OwnedGameItem> topGames) {}

    public record PlayerProfile(String steamId, String personaName, String avatarUrl, String profileUrl,
                                int personaState, String personaStateLabel,
                                String currentGameId, String currentGameName,
                                Integer steamLevel, Instant memberSince, boolean communityPublic) {}

    public record AccountStats(int totalGames, int playedGames, int unplayedGames,
                               double unplayedPercent, double totalPlaytimeHours,
                               double recent2WeeksHours, boolean libraryPublic) {}

    public record OwnedGameItem(long appId, String name, String headerImage,
                                int playtimeForeverMinutes, int playtime2WeeksMinutes,
                                Instant lastPlayedAt, String storeUrl) {}

    public record GameSearchResult(String query, String region, List<GamePriceCard> items) {}

    public record FeaturedCatalog(String region, Instant fetchedAt,
                                  List<GamePriceCard> topSellers,
                                  List<GamePriceCard> specials,
                                  List<GamePriceCard> newReleases) {}

    public record GamePriceCard(long appId, String name, String headerImage, String storeUrl,
                                String region, String currency, boolean isFree,
                                Integer initialCents, Integer finalCents, int discountPercent,
                                String initialFormatted, String finalFormatted,
                                Integer historyLowCents, String historyLowFormatted,
                                String releaseDate, List<String> platforms,
                                String shortDescription, Integer metacriticScore,
                                boolean owned, Integer ownedPlaytimeMinutes,
                                boolean watched, Integer watchedLowestCents, Integer watchedTargetCents) {}

    public record WatchlistRow(long appId, String name, String headerImage, String region, String currency,
                               boolean isFree, Integer initialCents, Integer finalCents, int discountPercent,
                               String priceFormatted, Integer lowestCents,
                               Integer historyLowCents, String historyLowCurrency,
                               Integer targetCents, String note, String releaseDate,
                               LocalDateTime priceUpdatedAt, LocalDateTime createdAt) {}

    public record WatchlistItemView(long appId, String name, String headerImage, String storeUrl,
                                    String region, String currency, boolean isFree,
                                    Integer initialCents, Integer finalCents, int discountPercent,
                                    String initialFormatted, String finalFormatted,
                                    Integer lowestCents, String lowestFormatted,
                                    Integer historyLowCents, String historyLowFormatted,
                                    Integer targetCents, String targetFormatted,
                                    boolean targetReached, boolean atHistoryLow,
                                    String note, String releaseDate,
                                    boolean owned, Integer ownedPlaytimeMinutes,
                                    Instant priceUpdatedAt, Instant createdAt) {}

    public record AddWatchlistRequest(@NotNull @Positive Long appId,
                                      @Size(max = 8) String region,
                                      @PositiveOrZero Integer targetCents,
                                      @Size(max = 240) String note) {}

    public record UpdateWatchlistRequest(@Size(max = 8) String region,
                                         @PositiveOrZero Integer targetCents,
                                         Boolean clearTarget,
                                         @Size(max = 240) String note) {}

    public record WatchlistRefreshResult(int total, int updated, int failed, Instant refreshedAt,
                                         List<WatchlistItemView> items) {}

    public record PriceSnapshot(boolean found, String currency, boolean isFree,
                                Integer initialCents, Integer finalCents, int discountPercent,
                                String initialFormatted, String finalFormatted) {}

    public record HistoryLowSnapshot(Integer cents, String currency) {}
}
