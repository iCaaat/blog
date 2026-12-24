package com.quzhijie.server.features.ai;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

public final class AiSettings {
    private AiSettings() {}

    public enum ApiType { CHAT_COMPLETIONS, RESPONSES }

    public enum KeySource { DATABASE, ENVIRONMENT, NONE }

    public record Stored(boolean enabled, String baseUrl, String modelName, ApiType apiType,
                         String encryptedKey, int revision) {}

    public record View(boolean enabled, String baseUrl, String modelName, ApiType apiType,
                       KeySource keySource, boolean encryptionReady, int revision) {}

    public record Draft(@NotNull Boolean enabled, @NotBlank @Size(max = 500) String baseUrl,
                        @NotBlank @Size(max = 160) String modelName, @NotNull ApiType apiType,
                        @Size(max = 4096) String apiKey, Boolean useEnvironmentKey,
                        @NotNull @PositiveOrZero Integer revision) {}

    public record TestResult(long elapsedMs) {}
}
