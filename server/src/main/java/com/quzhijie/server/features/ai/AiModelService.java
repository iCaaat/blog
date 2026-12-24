package com.quzhijie.server.features.ai;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.openai.OpenAiChatModel;
import org.springframework.ai.openai.OpenAiChatOptions;
import org.springframework.ai.openai.responses.OpenAiResponsesChatModel;
import org.springframework.ai.openai.responses.OpenAiResponsesChatOptions;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.time.Duration;
import java.util.EnumMap;
import java.util.Map;
import java.util.concurrent.TimeUnit;

@Service
public class AiModelService {
    private final AiSettingsService settingsService;
    private final Map<AiSettings.ApiType, ChatModel> models = new EnumMap<>(AiSettings.ApiType.class);
    private AiSettings.Stored cachedSettings;

    public AiModelService(AiSettingsService settingsService) {
        this.settingsService = settingsService;
    }

    public synchronized ChatModel model(AiSettings.ApiType requestedType) {
        AiSettings.Stored settings = settingsService.current();
        if (!settings.enabled()) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "请先在 AI 配置管理中启用模型");
        }
        if (!settings.equals(cachedSettings)) {
            models.clear();
            cachedSettings = settings;
        }
        AiSettings.ApiType type = requestedType == null ? settings.apiType() : requestedType;
        return models.computeIfAbsent(type, ignored -> create(settings, type));
    }

    private ChatModel create(AiSettings.Stored settings, AiSettings.ApiType type) {
        String apiKey = settingsService.resolveKey(settings);
        try {
            if (type == AiSettings.ApiType.RESPONSES) {
                return OpenAiResponsesChatModel.builder()
                        .options(OpenAiResponsesChatOptions.builder().apiKey(apiKey)
                                .baseUrl(settings.baseUrl()).model(settings.modelName())
                                .timeout(Duration.ofSeconds(60)).build())
                        .build();
            }
            return OpenAiChatModel.builder()
                    .options(OpenAiChatOptions.builder().apiKey(apiKey)
                            .baseUrl(settings.baseUrl()).model(settings.modelName())
                            .timeout(Duration.ofSeconds(60)).build())
                    .build();
        } catch (RuntimeException failure) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "无法创建模型，请检查 AI 配置");
        }
    }

    public AiSettings.TestResult test() {
        ChatModel model = model(null);
        try {
            long start = System.nanoTime();
            ChatClient.builder(model).build().prompt().user("Reply with OK.").call().content();
            return new AiSettings.TestResult(TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start));
        } catch (RuntimeException failure) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "模型连接失败，请检查地址、模型和 API Key");
        }
    }
}
