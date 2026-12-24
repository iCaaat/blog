package com.quzhijie.server.features.ai;

import org.springframework.core.env.Environment;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.net.URI;

@Service
public class AiSettingsService {
    private final AiSettingsMapper mapper;
    private final AiKeyCipher cipher;
    private final Environment environment;

    public AiSettingsService(AiSettingsMapper mapper, AiKeyCipher cipher, Environment environment) {
        this.mapper = mapper;
        this.cipher = cipher;
        this.environment = environment;
    }

    public AiSettings.View view() {
        return toView(current());
    }

    @Transactional
    public AiSettings.View save(AiSettings.Draft draft) {
        AiSettings.Stored previous = current();
        if (previous.revision() != draft.revision()) throw conflict();
        String url = validateUrl(draft.baseUrl());
        String key = previous.encryptedKey();
        if (Boolean.TRUE.equals(draft.useEnvironmentKey())) {
            if (hasText(draft.apiKey())) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "请选择一种 API Key 更新方式");
            }
            key = null;
        } else if (hasText(draft.apiKey())) {
            key = cipher.encrypt(draft.apiKey().trim());
        }
        if (draft.enabled() && key == null && !hasText(environmentKey())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "启用前请配置 API Key");
        }
        int revision = previous.revision();
        AiSettings.Stored next = new AiSettings.Stored(draft.enabled(), url, draft.modelName().trim(),
                draft.apiType(), key, revision);
        if (revision == 0) {
            try {
                mapper.insert(new AiSettings.Stored(next.enabled(), next.baseUrl(), next.modelName(),
                        next.apiType(), next.encryptedKey(), 1));
            } catch (DuplicateKeyException failure) {
                throw conflict();
            }
        } else if (mapper.update(next) != 1) {
            throw conflict();
        }
        return toView(new AiSettings.Stored(next.enabled(), next.baseUrl(), next.modelName(),
                next.apiType(), next.encryptedKey(), revision + 1));
    }

    AiSettings.Stored current() {
        AiSettings.Stored settings = mapper.find();
        if (settings != null) return settings;
        boolean enabled = "openai".equalsIgnoreCase(environment.getProperty("spring.ai.model.chat", "none"));
        AiSettings.ApiType type = "responses".equalsIgnoreCase(environment.getProperty("spring.ai.openai.chat.api"))
                ? AiSettings.ApiType.RESPONSES : AiSettings.ApiType.CHAT_COMPLETIONS;
        String modelProperty = type == AiSettings.ApiType.RESPONSES
                ? "spring.ai.openai.responses.model" : "spring.ai.openai.chat.model";
        return new AiSettings.Stored(enabled, environment.getProperty("spring.ai.openai.base-url",
                "https://api.openai.com/v1"), environment.getProperty(modelProperty, "gpt-4o-mini"), type, null, 0);
    }

    String resolveKey(AiSettings.Stored settings) {
        String key = settings.encryptedKey() == null ? environmentKey() : cipher.decrypt(settings.encryptedKey());
        if (!hasText(key)) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "请先配置 AI API Key");
        }
        return key;
    }

    private AiSettings.View toView(AiSettings.Stored settings) {
        AiSettings.KeySource source = settings.encryptedKey() != null ? AiSettings.KeySource.DATABASE
                : hasText(environmentKey()) ? AiSettings.KeySource.ENVIRONMENT : AiSettings.KeySource.NONE;
        return new AiSettings.View(settings.enabled(), settings.baseUrl(), settings.modelName(), settings.apiType(),
                source, cipher.ready(), settings.revision());
    }

    private String environmentKey() {
        return environment.getProperty("BLOG_AI_API_KEY", environment.getProperty("spring.ai.openai.api-key", ""));
    }

    private String validateUrl(String value) {
        try {
            URI uri = URI.create(value.trim());
            if (("https".equalsIgnoreCase(uri.getScheme()) || "http".equalsIgnoreCase(uri.getScheme()))
                    && uri.getHost() != null && uri.getUserInfo() == null
                    && uri.getQuery() == null && uri.getFragment() == null) {
                return value.trim().replaceAll("/+$", "");
            }
        } catch (IllegalArgumentException ignored) {
        }
        throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "请输入有效的 HTTP 或 HTTPS Base URL");
    }

    private boolean hasText(String value) {
        return value != null && !value.isBlank();
    }

    private ResponseStatusException conflict() {
        return new ResponseStatusException(HttpStatus.CONFLICT, "配置已被修改，请刷新后重试");
    }
}
