package com.quzhijie.server.features.learning;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.model.ChatResponse;
import com.quzhijie.server.features.ai.AiModelService;
import com.quzhijie.server.features.ai.AiSettings;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.util.concurrent.TimeUnit;

@Service
public class LearningService {
    private final AiModelService models;

    public LearningService(AiModelService models) {
        this.models = models;
    }

    public String ask(String question) {
        var model = models.model(null);
        try {
            // 每次请求独立构造提示词并调用云模型。
            return ChatClient.builder(model).build()
                    .prompt()
                    .user(question)
                    .call()
                    .content();
        } catch (RuntimeException failure) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "模型调用失败，请检查 AI 配置");
        }
    }

    public TimedAnswer askResponses(String question) {
        // 专门选择通过 /v1/responses 调用的模型。
        var model = models.model(AiSettings.ApiType.RESPONSES);
        try {
            ChatClient client = ChatClient.builder(model).build();
            long start = System.nanoTime();
            ChatResponse response = client.prompt()
                    .user(question)
                    .call()
                    .chatResponse();
            long elapsedMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start);

            String answer = response == null || response.getResult() == null
                    ? "" : response.getResult().getOutput().getText();
            return new TimedAnswer(answer, elapsedMs);
        } catch (RuntimeException failure) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Responses 模型调用失败，请检查 AI 配置");
        }
    }

    public record TimedAnswer(String answer, long elapsedMs) {}
}
